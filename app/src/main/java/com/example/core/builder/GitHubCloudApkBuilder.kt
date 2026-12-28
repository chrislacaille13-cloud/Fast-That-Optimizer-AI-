package com.example.core.builder

import android.content.Context
import android.net.Uri
import android.util.Base64
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BuiltApkArtifact(
  val apkFile: File,
  val fileName: String,
  val sizeBytes: Long,
  val sha256: String,
  val methodLabel: String,
  val workflowUrl: String? = null,
)

/**
 * Turns any project .zip into a real compiled .apk using GitHub Actions via pure HTTPS
 * (zero Firebase or 3P dependencies), or extracts pre-built .apk files directly on-device.
 */
class GitHubCloudApkBuilder(
  private val context: Context,
  private val githubApiBase: String = "https://api.github.com",
  private val pollIntervalMs: Long = 5_000L,
  private val maxPollAttempts: Int = 72,
) {

  companion object {
    private const val WORKFLOW_FILENAME = "deviceguard-zip-to-apk.yml"
    private const val MAX_ZIP_ENTRIES = 800
    private const val MAX_SINGLE_ENTRY_BYTES = 3 * 1024 * 1024
    private const val MAX_TOTAL_UPLOAD_BYTES = 20 * 1024 * 1024
  }

  private val builtApksDir: File
    get() = File(context.filesDir, "built_apks").apply { mkdirs() }

  /**
   * Unpacks a .zip that already contains an .apk (such as a GitHub Artifact ZIP or .apks bundle)
   * directly on-device with zero network access.
   */
  suspend fun extractPrebuiltApkFromZip(
    zipUri: Uri,
    fallbackName: String = "extracted-app.apk",
  ): Result<BuiltApkArtifact> = withContext(Dispatchers.IO) {
    runCatching {
      val raw = context.contentResolver.openInputStream(zipUri)
        ?: throw IllegalStateException("Could not open selected ZIP file.")
      var outFile: File? = null
      var apkName = fallbackName

      raw.use { stream ->
        ZipInputStream(BufferedInputStream(stream)).use { zis ->
          var entry: ZipEntry? = zis.nextEntry
          while (entry != null) {
            val clean = entry.name.replace('\\', '/')
            if (!entry.isDirectory && !clean.contains("..") && clean.lowercase(Locale.US).endsWith(".apk")) {
              val baseName = clean.substringAfterLast('/').ifBlank { fallbackName }
              val safeName = baseName.replace(Regex("[^A-Za-z0-9._-]"), "_")
              val target = File(builtApksDir, "${System.currentTimeMillis()}_$safeName")
              FileOutputStream(target).use { fos ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                  val r = zis.read(buf)
                  if (r <= 0) break
                  fos.write(buf, 0, r)
                }
              }
              outFile = target
              apkName = baseName
              break
            }
            zis.closeEntry()
            entry = zis.nextEntry
          }
        }
      }

      val finalFile = outFile ?: throw IllegalStateException("No .apk file found inside this ZIP archive.")
      BuiltApkArtifact(
        apkFile = finalFile,
        fileName = apkName,
        sizeBytes = finalFile.length(),
        sha256 = sha256File(finalFile),
        methodLabel = "Extracted Locally from ZIP",
      )
    }
  }

  /**
   * Uploads project files from [zipUri] to a private GitHub repository via Git Trees API,
   * triggers GitHub Actions to compile the Android/Flutter/React Native source into an APK,
   * polls until completion, and extracts the resulting .apk onto the phone.
   */
  suspend fun buildApkViaGitHubActions(
    zipUri: Uri,
    analysis: ZipProjectAnalysis,
    githubToken: String,
    repoNameInput: String,
    offlineMode: Boolean,
    onProgress: (String) -> Unit,
  ): Result<BuiltApkArtifact> = withContext(Dispatchers.IO) {
    runCatching {
      if (offlineMode) {
        error("Offline Mode is ON. Disable Offline Mode in Settings or Verify to compile on GitHub Actions.")
      }
      val token = githubToken.trim()
      if (token.isEmpty()) {
        error("Enter your GitHub Personal Access Token (with repo + workflow scopes).")
      }

      onProgress("Unpacking source files from ${analysis.fileName}…")
      val projectFiles = unpackZipEntries(zipUri, analysis)

      onProgress("Authenticating with GitHub…")
      val userResp = executeHttp(
        url = "${githubApiBase.trimEnd('/')}/user",
        method = "GET",
        headers = githubHeaders(token),
      )
      if (userResp.code !in 200..299) {
        val hint = when (userResp.code) {
          401 -> "Your GitHub token is invalid or expired. Tap 'Get GitHub Token' to generate a new one."
          403 -> "GitHub rejected access (rate limit or missing permissions). Check token scopes."
          else -> extractErrorMessage(userResp.body)
        }
        error("GitHub login failed (HTTP ${userResp.code}): $hint")
      }
      val owner = JSONObject(userResp.body).optString("login")
        .ifBlank { error("Could not resolve GitHub username from token.") }

      val cleanRepo = repoNameInput.trim()
        .substringAfterLast('/')
        .replace(Regex("[^A-Za-z0-9._-]"), "-")
        .ifBlank { "deviceguard-apk-builder" }

      onProgress("Preparing repository $owner/$cleanRepo…")
      val defaultBranch = ensureBuildRepo(owner, cleanRepo, token)

      onProgress("Reading base branch '$defaultBranch'…")
      val headCommitSha = fetchHeadCommitSha(owner, cleanRepo, defaultBranch, token)

      onProgress("Uploading ${projectFiles.size} project files to GitHub…")
      val treeEntries = JSONArray()
      var uploaded = 0
      var inlineCount = 0
      projectFiles.forEach { (path, bytes) ->
        val mode = if (path.endsWith("gradlew") || path.endsWith(".sh")) "100755" else "100644"
        if (isInlineTextFile(path, bytes)) {
          treeEntries.put(
            JSONObject()
              .put("path", path)
              .put("mode", mode)
              .put("type", "blob")
              .put("content", String(bytes, Charsets.UTF_8)),
          )
          inlineCount++
        } else {
          val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
          val blobReq = JSONObject().put("content", b64).put("encoding", "base64").toString()
          val blobResp = executeHttp(
            url = "${githubApiBase.trimEnd('/')}/repos/${enc(owner)}/${enc(cleanRepo)}/git/blobs",
            method = "POST",
            headers = githubHeaders(token),
            body = blobReq,
          )
          if (blobResp.code !in 200..299) {
            error("Failed uploading '$path' (HTTP ${blobResp.code}): ${extractErrorMessage(blobResp.body)}")
          }
          val blobSha = JSONObject(blobResp.body).getString("sha")
          treeEntries.put(
            JSONObject()
              .put("path", path)
              .put("mode", mode)
              .put("type", "blob")
              .put("sha", blobSha),
          )
        }
        uploaded++
        if (uploaded % 20 == 0 || uploaded == projectFiles.size) {
          onProgress("Packaged $uploaded / ${projectFiles.size} files ($inlineCount fast inline)…")
        }
      }

      onProgress("Creating atomic Git tree & commit…")
      val treeResp = executeHttp(
        url = "${githubApiBase.trimEnd('/')}/repos/${enc(owner)}/${enc(cleanRepo)}/git/trees",
        method = "POST",
        headers = githubHeaders(token),
        body = JSONObject().put("tree", treeEntries).toString(),
      )
      if (treeResp.code !in 200..299) {
        error("Could not create Git tree (HTTP ${treeResp.code}): ${extractErrorMessage(treeResp.body)}")
      }
      val newTreeSha = JSONObject(treeResp.body).getString("sha")

      val commitBody = JSONObject()
        .put("message", "DeviceGuard ZIP → APK build: ${analysis.fileName}")
        .put("tree", newTreeSha)
        .put("parents", JSONArray().put(headCommitSha))
        .toString()
      val commitResp = executeHttp(
        url = "${githubApiBase.trimEnd('/')}/repos/${enc(owner)}/${enc(cleanRepo)}/git/commits",
        method = "POST",
        headers = githubHeaders(token),
        body = commitBody,
      )
      if (commitResp.code !in 200..299) {
        error("Could not create commit (HTTP ${commitResp.code}): ${extractErrorMessage(commitResp.body)}")
      }
      val newCommitSha = JSONObject(commitResp.body).getString("sha")

      val refPatch = executeHttp(
        url = "${githubApiBase.trimEnd('/')}/repos/${enc(owner)}/${enc(cleanRepo)}/git/refs/heads/${enc(defaultBranch)}",
        method = "PATCH",
        headers = githubHeaders(token),
        body = JSONObject().put("sha", newCommitSha).put("force", true).toString(),
      )
      if (refPatch.code !in 200..299) {
        error("Could not update branch ref (HTTP ${refPatch.code}): ${extractErrorMessage(refPatch.body)}")
      }

      // Give push trigger a moment to register; only dispatch if push didn't start a run quickly
      val pushTimeMs = System.currentTimeMillis()
      onProgress("Queued on GitHub Actions ubuntu-latest runner…")
      var runId: Long? = null
      var runHtmlUrl: String? = null
      var finalConclusion = ""
      var dispatchAttempted = false

      for (attempt in 1..maxPollAttempts) {
        delay(pollIntervalMs)
        val runsResp = executeHttp(
          url = "${githubApiBase.trimEnd('/')}/repos/${enc(owner)}/${enc(cleanRepo)}/actions/runs?per_page=10",
          method = "GET",
          headers = githubHeaders(token),
        )
        if (runsResp.code in 200..299) {
          val runs = JSONObject(runsResp.body).optJSONArray("workflow_runs") ?: JSONArray()
          var match: JSONObject? = null
          for (i in 0 until runs.length()) {
            val r = runs.optJSONObject(i) ?: continue
            if (r.optString("head_sha") == newCommitSha) {
              match = r
              break
            }
          }
          if (match != null) {
            runId = match.optLong("id")
            runHtmlUrl = match.optString("html_url").ifBlank { null }
            val status = match.optString("status")
            val conclusion = match.optString("conclusion")
            val elapsedSec = ((System.currentTimeMillis() - pushTimeMs) / 1000L).coerceAtLeast(1L)
            onProgress("GitHub Actions: $status (${elapsedSec}s)…")
            if (status == "completed") {
              finalConclusion = conclusion
              break
            }
          } else {
            if (!dispatchAttempted && attempt >= 2) {
              dispatchAttempted = true
              executeHttp(
                url = "${githubApiBase.trimEnd('/')}/repos/${enc(owner)}/${enc(cleanRepo)}/actions/workflows/$WORKFLOW_FILENAME/dispatches",
                method = "POST",
                headers = githubHeaders(token),
                body = JSONObject().put("ref", defaultBranch).toString(),
              )
            }
            onProgress("Waiting for GitHub Actions runner to pick up commit ($attempt)…")
          }
        }
      }

      if (runId == null || finalConclusion.isEmpty()) {
        error("Timed out waiting for GitHub Actions build. Check Actions tab in $owner/$cleanRepo.")
      }
      if (finalConclusion != "success") {
        error("GitHub Actions build finished with '$finalConclusion'. Open run logs: ${runHtmlUrl ?: "$owner/$cleanRepo/actions"}")
      }

      onProgress("Build succeeded! Fetching compiled APK artifact…")
      val artResp = executeHttp(
        url = "${githubApiBase.trimEnd('/')}/repos/${enc(owner)}/${enc(cleanRepo)}/actions/runs/$runId/artifacts",
        method = "GET",
        headers = githubHeaders(token),
      )
      if (artResp.code !in 200..299) {
        error("Could not list build artifacts (HTTP ${artResp.code}).")
      }
      val artifacts = JSONObject(artResp.body).optJSONArray("artifacts") ?: JSONArray()
      if (artifacts.length() == 0) {
        error("Build succeeded, but no APK artifact was uploaded.")
      }
      val downloadUrl = artifacts.getJSONObject(0).getString("archive_download_url")

      onProgress("Downloading & extracting .apk…")
      val apkFile = downloadArtifactAndExtractApk(
        artifactUrl = downloadUrl,
        token = token,
        baseName = analysis.fileName.removeSuffix(".zip"),
      )

      BuiltApkArtifact(
        apkFile = apkFile,
        fileName = apkFile.name,
        sizeBytes = apkFile.length(),
        sha256 = sha256File(apkFile),
        methodLabel = "Compiled on GitHub Actions ($owner/$cleanRepo)",
        workflowUrl = runHtmlUrl,
      )
    }
  }

  private fun unpackZipEntries(
    zipUri: Uri,
    analysis: ZipProjectAnalysis,
  ): LinkedHashMap<String, ByteArray> {
    val rawEntries = LinkedHashMap<String, ByteArray>()
    var totalBytes = 0L

    context.contentResolver.openInputStream(zipUri)?.use { stream ->
      ZipInputStream(BufferedInputStream(stream)).use { zis ->
        var entry = zis.nextEntry
        while (entry != null && rawEntries.size < MAX_ZIP_ENTRIES) {
          val rel = entry.name.replace('\\', '/').trimStart('/')
          val lower = rel.lowercase(Locale.US)
          val skip = entry.isDirectory ||
            rel.contains("..") ||
            lower.startsWith(".git/") ||
            lower.contains("/.git/") ||
            lower.contains("/build/") ||
            lower.startsWith("build/") ||
            lower.contains("/.gradle/") ||
            lower.contains("node_modules/")

          if (!skip && rel.isNotBlank()) {
            val bytes = readEntryBounded(zis, MAX_SINGLE_ENTRY_BYTES)
            if (bytes != null && totalBytes + bytes.size <= MAX_TOTAL_UPLOAD_BYTES) {
              rawEntries[rel] = bytes
              totalBytes += bytes.size
            }
          }
          zis.closeEntry()
          entry = zis.nextEntry
        }
      }
    } ?: error("Could not read selected ZIP file.")

    if (rawEntries.isEmpty()) {
      error("ZIP archive has no usable source files.")
    }

    // Unwrap single wrapper folder (e.g. my-project-main/app/... -> app/...)
    val firstSegments = rawEntries.keys.map { it.substringBefore('/', "") }.toSet()
    val unwrapped = LinkedHashMap<String, ByteArray>()
    if (firstSegments.size == 1 && firstSegments.first().isNotBlank() &&
      rawEntries.keys.all { it.contains('/') } &&
      !rawEntries.keys.any { it.startsWith("app/") || it.startsWith("gradle/") }
    ) {
      val prefix = firstSegments.first() + "/"
      rawEntries.forEach { (k, v) ->
        val stripped = k.removePrefix(prefix)
        if (stripped.isNotBlank()) unwrapped[stripped] = v
      }
    } else {
      unwrapped.putAll(rawEntries)
    }

    if (unwrapped.containsKey(".env.example") && !unwrapped.containsKey(".env")) {
      unwrapped[".env"] = unwrapped.getValue(".env.example")
    }

    // Ensure Android Gradle projects always have android.useAndroidX=true
    val isAndroidGradle = unwrapped.keys.any { it.endsWith("settings.gradle") || it.endsWith("settings.gradle.kts") }
    if (isAndroidGradle && !unwrapped.containsKey("gradle.properties")) {
      unwrapped["gradle.properties"] = (
        "org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\n" +
          "android.useAndroidX=true\n" +
          "android.nonTransitiveRClass=true\n"
        ).toByteArray(Charsets.UTF_8)
    }

    val workflowWithDispatch = ensureDispatchableWorkflow(analysis)
    unwrapped[".github/workflows/$WORKFLOW_FILENAME"] = workflowWithDispatch.toByteArray(Charsets.UTF_8)
    return unwrapped
  }

  private fun isInlineTextFile(path: String, bytes: ByteArray): Boolean {
    if (bytes.size > 256 * 1024) return false
    val lower = path.lowercase(Locale.US)
    val textExt = listOf(
      ".kt", ".kts", ".java", ".xml", ".gradle", ".properties", ".toml", ".json",
      ".yml", ".yaml", ".md", ".txt", ".pro", ".sh", ".dart", ".js", ".ts", ".tsx",
      ".jsx", ".css", ".html", ".svg", ".env", "gradlew", ".gitignore",
    )
    if (textExt.none { lower.endsWith(it) || lower == it }) return false
    // Reject binary content containing null bytes
    return bytes.none { it == 0.toByte() }
  }

  private fun ensureDispatchableWorkflow(analysis: ZipProjectAnalysis): String {
    val raw = analysis.workflowYaml
    return if ("workflow_dispatch" in raw) raw else "on:\n  workflow_dispatch:\n$raw"
  }

  private suspend fun ensureBuildRepo(owner: String, repo: String, token: String): String {
    val check = executeHttp(
      url = "${githubApiBase.trimEnd('/')}/repos/${enc(owner)}/${enc(repo)}",
      method = "GET",
      headers = githubHeaders(token),
    )
    if (check.code in 200..299) {
      return JSONObject(check.body).optString("default_branch").ifBlank { "main" }
    }
    if (check.code != 404) {
      error("Could not access repository $owner/$repo (HTTP ${check.code}): ${extractErrorMessage(check.body)}")
    }
    val createBody = JSONObject()
      .put("name", repo)
      .put("private", true)
      .put("auto_init", true)
      .put("description", "Automated ZIP-to-APK builds from DeviceGuard - APK Builder")
      .toString()
    val created = executeHttp(
      url = "${githubApiBase.trimEnd('/')}/user/repos",
      method = "POST",
      headers = githubHeaders(token),
      body = createBody,
    )
    if (created.code !in 200..299) {
      error("Could not create repo $repo (HTTP ${created.code}): ${extractErrorMessage(created.body)}")
    }
    delay(1_200L)
    return JSONObject(created.body).optString("default_branch").ifBlank { "main" }
  }

  private suspend fun fetchHeadCommitSha(owner: String, repo: String, branch: String, token: String): String {
    var lastError = ""
    for (attempt in 1..4) {
      val refResp = executeHttp(
        url = "${githubApiBase.trimEnd('/')}/repos/${enc(owner)}/${enc(repo)}/git/ref/heads/${enc(branch)}",
        method = "GET",
        headers = githubHeaders(token),
      )
      if (refResp.code in 200..299) {
        return JSONObject(refResp.body).getJSONObject("object").getString("sha")
      }
      lastError = "HTTP ${refResp.code}: ${extractErrorMessage(refResp.body)}"
      if (attempt < 4) delay(1_200L)
    }
    error("Branch '$branch' not found in $owner/$repo ($lastError). Make sure the repo has at least one commit and token has 'repo' scope.")
  }

  private fun downloadArtifactAndExtractApk(
    artifactUrl: String,
    token: String,
    baseName: String,
  ): File {
    val initialConn = (URL(artifactUrl).openConnection() as HttpURLConnection).apply {
      requestMethod = "GET"
      instanceFollowRedirects = false
      connectTimeout = 20_000
      readTimeout = 45_000
      githubHeaders(token).forEach { (k, v) -> setRequestProperty(k, v) }
    }
    val finalStream = try {
      val code = initialConn.responseCode
      if (code in 300..399) {
        val redirectedUrl = initialConn.getHeaderField("Location")
          ?: error("Artifact redirect URL missing.")
        initialConn.disconnect()
        // Do NOT forward GitHub Authorization header to Azure blob storage redirect target
        val cdnConn = (URL(redirectedUrl).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 20_000
          readTimeout = 60_000
        }
        if (cdnConn.responseCode !in 200..299) {
          val code2 = cdnConn.responseCode
          cdnConn.disconnect()
          error("Failed downloading artifact payload (HTTP $code2).")
        }
        cdnConn.inputStream
      } else if (code in 200..299) {
        initialConn.inputStream
      } else {
        val errCode = code
        initialConn.disconnect()
        error("Failed fetching artifact (HTTP $errCode).")
      }
    } catch (e: Throwable) {
      initialConn.disconnect()
      throw e
    }

    val cleanBase = baseName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "app" }
    var extractedApk: File? = null
    finalStream.use { raw ->
      ZipInputStream(BufferedInputStream(raw)).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          val lower = entry.name.lowercase(Locale.US)
          if (!entry.isDirectory && !entry.name.contains("..") && lower.endsWith(".apk")) {
            val out = File(builtApksDir, "${cleanBase}_${System.currentTimeMillis()}.apk")
            FileOutputStream(out).use { fos ->
              val buf = ByteArray(16 * 1024)
              while (true) {
                val r = zis.read(buf)
                if (r <= 0) break
                fos.write(buf, 0, r)
              }
            }
            extractedApk = out
            break
          }
          zis.closeEntry()
          entry = zis.nextEntry
        }
      }
    }
    return extractedApk ?: error("Artifact archive did not contain a compiled .apk file.")
  }

  private fun readEntryBounded(zis: ZipInputStream, maxBytes: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
      val r = zis.read(buf)
      if (r <= 0) break
      total += r
      if (total > maxBytes) return null
      out.write(buf, 0, r)
    }
    return out.toByteArray()
  }

  private fun githubHeaders(token: String): Map<String, String> = mapOf(
    "Authorization" to "Bearer $token",
    "Accept" to "application/vnd.github+json",
    "X-GitHub-Api-Version" to "2022-11-28",
    "Content-Type" to "application/json; charset=utf-8",
    "User-Agent" to "DeviceGuard-APK-Builder-Android",
  )

  private data class HttpResponse(val code: Int, val body: String)

  private fun executeHttp(
    url: String,
    method: String,
    headers: Map<String, String> = emptyMap(),
    body: String? = null,
  ): HttpResponse {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
      try {
        requestMethod = method
      } catch (e: java.net.ProtocolException) {
        if (method.equals("PATCH", ignoreCase = true)) {
          requestMethod = "POST"
          setRequestProperty("X-HTTP-Method-Override", "PATCH")
        } else {
          throw e
        }
      }
      connectTimeout = 20_000
      readTimeout = 30_000
      instanceFollowRedirects = true
      headers.forEach { (k, v) -> setRequestProperty(k, v) }
      if (body != null) doOutput = true
    }
    return try {
      if (body != null) {
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
      }
      val code = conn.responseCode
      val stream = if (code in 200..299) {
        runCatching { conn.inputStream }.getOrNull()
      } else {
        conn.errorStream
      }
      val text = stream?.let {
        BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
      } ?: ""
      HttpResponse(code, text)
    } finally {
      conn.disconnect()
    }
  }

  private fun extractErrorMessage(body: String): String {
    if (body.isBlank()) return "Empty response"
    return runCatching { JSONObject(body).optString("message") }.getOrDefault("")
      .ifBlank { body.take(180).replace('\n', ' ') }
  }

  private fun sha256File(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
      val buf = ByteArray(16 * 1024)
      while (true) {
        val r = input.read(buf)
        if (r <= 0) break
        digest.update(buf, 0, r)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }

  private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
