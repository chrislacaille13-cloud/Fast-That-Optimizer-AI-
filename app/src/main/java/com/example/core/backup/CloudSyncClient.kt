package com.example.core.backup

import android.os.Build
import android.util.Base64
import com.example.data.CloudProviderMode
import com.example.data.UserSettings
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class CloudPushResult(
  val summary: String,
  val updatedGistId: String? = null,
  val remoteLocation: String = "",
)

data class CloudPullResult(
  val rawJson: String,
  val summary: String,
)

data class CloudTestResult(
  val ok: Boolean,
  val detail: String,
)

/**
 * Pure-HTTPS Cloud Save & Restore client using java.net.HttpURLConnection (zero Firebase or 3P SDKs).
 * Supports GitHub Private Gist, GitHub Private Repo, WebDAV, Supabase PostgREST, and Custom HTTPS REST.
 */
class CloudSyncClient(
  private val githubApiBase: String = "https://api.github.com",
) {

  companion object {
    const val GIST_FILENAME = "deviceguard_cloud_backup.json"
    const val CLOUD_FORMAT_V1 = "deviceguard_cloud_v1"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 25_000
  }

  fun buildEnvelopeJson(bundle: BackupPayloadBundle): String = JSONObject().apply {
    put("cloudFormat", CLOUD_FORMAT_V1)
    put("appName", "DeviceGuard - APK Builder")
    put("deviceLabel", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
    put("updatedAtMillis", System.currentTimeMillis())
    put("checksumSha256", bundle.checksumSha256)
    put("scanCount", bundle.scanCount)
    put("malwareLogCount", bundle.malwareLogCount)
    put("chatCount", bundle.chatCount)
    put("checklistCount", bundle.checklistCount)
    put("payloadJson", bundle.json)
  }.toString()

  suspend fun testConnection(settings: UserSettings): Result<CloudTestResult> = withContext(Dispatchers.IO) {
    runCatching {
      requireOnline(settings)
      when (settings.cloudProviderMode) {
        CloudProviderMode.NONE -> error("Select a cloud provider first (GitHub, WebDAV, Supabase, or Custom HTTPS).")
        CloudProviderMode.GITHUB_GIST -> testGitHubUser(settings.githubToken)
        CloudProviderMode.GITHUB_REPO -> testGitHubRepo(settings.githubToken, settings.githubRepoOwnerSlashName)
        CloudProviderMode.WEBDAV -> testWebDav(settings)
        CloudProviderMode.SUPABASE -> testSupabase(settings)
        CloudProviderMode.CUSTOM_REST -> testCustomRest(settings)
      }
    }
  }

  suspend fun pushBackup(settings: UserSettings, bundle: BackupPayloadBundle): Result<CloudPushResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        requireOnline(settings)
        val envelope = buildEnvelopeJson(bundle)
        when (settings.cloudProviderMode) {
          CloudProviderMode.NONE -> error("Cloud sync is set to Local Only. Pick a cloud provider first.")
          CloudProviderMode.GITHUB_GIST -> pushGitHubGist(settings, envelope, bundle)
          CloudProviderMode.GITHUB_REPO -> pushGitHubRepo(settings, envelope, bundle)
          CloudProviderMode.WEBDAV -> pushWebDav(settings, envelope, bundle)
          CloudProviderMode.SUPABASE -> pushSupabase(settings, envelope, bundle)
          CloudProviderMode.CUSTOM_REST -> pushCustomRest(settings, envelope, bundle)
        }
      }
    }

  suspend fun pullBackup(settings: UserSettings): Result<CloudPullResult> = withContext(Dispatchers.IO) {
    runCatching {
      requireOnline(settings)
      when (settings.cloudProviderMode) {
        CloudProviderMode.NONE -> error("Cloud sync is set to Local Only. Pick a cloud provider first.")
        CloudProviderMode.GITHUB_GIST -> pullGitHubGist(settings)
        CloudProviderMode.GITHUB_REPO -> pullGitHubRepo(settings)
        CloudProviderMode.WEBDAV -> pullWebDav(settings)
        CloudProviderMode.SUPABASE -> pullSupabase(settings)
        CloudProviderMode.CUSTOM_REST -> pullCustomRest(settings)
      }
    }
  }

  private fun requireOnline(settings: UserSettings) {
    if (settings.offlineMode) {
      error("Offline Mode is ON. Turn off Offline Mode in Settings or Verify before syncing.")
    }
  }

  // ---- GitHub Gist ----

  private fun testGitHubUser(token: String): CloudTestResult {
    val cleanToken = token.trim()
    if (cleanToken.isEmpty()) error("Enter your GitHub Personal Access Token first.")
    val resp = executeHttp(
      url = "${githubApiBase.trimEnd('/')}/user",
      method = "GET",
      headers = githubHeaders(cleanToken),
    )
    if (resp.code !in 200..299) {
      error("GitHub auth failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    val login = runCatching { JSONObject(resp.body).optString("login") }.getOrDefault("")
    return CloudTestResult(
      ok = true,
      detail = if (login.isNotBlank()) "Connected to GitHub as @$login" else "GitHub token verified (HTTP ${resp.code})",
    )
  }

  private fun pushGitHubGist(
    settings: UserSettings,
    envelope: String,
    bundle: BackupPayloadBundle,
  ): CloudPushResult {
    val token = settings.githubToken.trim()
    if (token.isEmpty()) error("Enter a GitHub Personal Access Token (with gist scope).")

    val bodyObj = JSONObject().apply {
      put("description", "DeviceGuard - APK Builder encrypted/checksummed cloud backup")
      put("public", false)
      put(
        "files",
        JSONObject().put(GIST_FILENAME, JSONObject().put("content", envelope)),
      )
    }

    val existingId = settings.githubGistId.trim()
    var resp: HttpResponse? = null
    if (existingId.isNotEmpty()) {
      resp = executeHttp(
        url = "${githubApiBase.trimEnd('/')}/gists/${urlEncode(existingId)}",
        method = "PATCH",
        headers = githubHeaders(token),
        body = bodyObj.toString(),
      )
    }
    if (resp == null || resp.code == 404) {
      resp = executeHttp(
        url = "${githubApiBase.trimEnd('/')}/gists",
        method = "POST",
        headers = githubHeaders(token),
        body = bodyObj.toString(),
      )
    }
    if (resp.code !in 200..299) {
      error("GitHub Gist upload failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    val json = JSONObject(resp.body)
    val gistId = json.optString("id").ifBlank { existingId }
    val kb = "%.1f KB".format(bundle.sizeBytes / 1024.0)
    return CloudPushResult(
      summary = "Synced to private GitHub Gist (${gistId.take(8)}… • $kb • SHA-256 ${bundle.checksumSha256.take(8)}).",
      updatedGistId = gistId.ifBlank { null },
      remoteLocation = gistId,
    )
  }

  private fun pullGitHubGist(settings: UserSettings): CloudPullResult {
    val token = settings.githubToken.trim()
    if (token.isEmpty()) error("Enter your GitHub Personal Access Token.")

    val targetId = settings.githubGistId.trim()
    val gistObj: JSONObject = if (targetId.isNotEmpty()) {
      val resp = executeHttp(
        url = "${githubApiBase.trimEnd('/')}/gists/${urlEncode(targetId)}",
        method = "GET",
        headers = githubHeaders(token),
      )
      if (resp.code !in 200..299) {
        error("Could not fetch GitHub Gist (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
      }
      JSONObject(resp.body)
    } else {
      val resp = executeHttp(
        url = "${githubApiBase.trimEnd('/')}/gists?per_page=30",
        method = "GET",
        headers = githubHeaders(token),
      )
      if (resp.code !in 200..299) {
        error("Could not list GitHub Gists (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
      }
      val arr = JSONArray(resp.body)
      var found: JSONObject? = null
      for (i in 0 until arr.length()) {
        val candidate = arr.optJSONObject(i) ?: continue
        val files = candidate.optJSONObject("files") ?: continue
        if (files.has(GIST_FILENAME)) {
          val id = candidate.optString("id")
          // Fetch full gist detail because list response omits file contents
          val detailResp = executeHttp(
            url = "${githubApiBase.trimEnd('/')}/gists/${urlEncode(id)}",
            method = "GET",
            headers = githubHeaders(token),
          )
          if (detailResp.code in 200..299) {
            found = JSONObject(detailResp.body)
            break
          }
        }
      }
      found ?: error("No Gist containing $GIST_FILENAME was found in your GitHub account.")
    }

    val files = gistObj.optJSONObject("files") ?: error("Gist contains no files.")
    val fileObj = files.optJSONObject(GIST_FILENAME)
      ?: files.keys().asSequence().firstOrNull()?.let { files.optJSONObject(it) }
      ?: error("No backup JSON found inside Gist.")

    val rawUrl = fileObj.optString("raw_url")
    val content = if (!fileObj.optBoolean("truncated", false) && fileObj.optString("content").isNotBlank()) {
      fileObj.optString("content")
    } else if (rawUrl.isNotBlank()) {
      val rawResp = executeHttp(url = rawUrl, method = "GET", headers = githubHeaders(token))
      if (rawResp.code !in 200..299) error("Could not download raw Gist file (HTTP ${rawResp.code}).")
      rawResp.body
    } else {
      error("Gist backup file is empty.")
    }

    val gistId = gistObj.optString("id")
    return CloudPullResult(
      rawJson = content,
      summary = "Pulled backup from GitHub Gist ${gistId.take(8)}…",
    )
  }

  // ---- GitHub Repository ----

  private fun parseOwnerRepo(raw: String): Pair<String, String> {
    val parts = raw.trim().trim('/').split('/')
    if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
      error("Enter repository as owner/repo (for example: octocat/deviceguard-backups).")
    }
    return parts[0] to parts[1]
  }

  private fun testGitHubRepo(token: String, repoRaw: String): CloudTestResult {
    val cleanToken = token.trim()
    if (cleanToken.isEmpty()) error("Enter your GitHub Personal Access Token.")
    val (owner, repo) = parseOwnerRepo(repoRaw)
    val resp = executeHttp(
      url = "${githubApiBase.trimEnd('/')}/repos/${urlEncode(owner)}/${urlEncode(repo)}",
      method = "GET",
      headers = githubHeaders(cleanToken),
    )
    if (resp.code !in 200..299) {
      error("GitHub repo check failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    val priv = runCatching { JSONObject(resp.body).optBoolean("private", false) }.getOrDefault(false)
    val visibility = if (priv) "private" else "public"
    return CloudTestResult(
      ok = true,
      detail = "Connected to $visibility repo $owner/$repo",
    )
  }

  private fun pushGitHubRepo(
    settings: UserSettings,
    envelope: String,
    bundle: BackupPayloadBundle,
  ): CloudPushResult {
    val token = settings.githubToken.trim()
    if (token.isEmpty()) error("Enter a GitHub Personal Access Token (Contents: Read & Write).")
    val (owner, repo) = parseOwnerRepo(settings.githubRepoOwnerSlashName)
    val branch = settings.githubRepoBranch.trim().ifBlank { "main" }
    val relPath = settings.githubRepoPath.trim().trimStart('/').ifBlank { "backups/$GIST_FILENAME" }
    val encodedPath = relPath.split('/').filter { it.isNotBlank() }.joinToString("/") { urlEncode(it) }
    val contentsUrl = "${githubApiBase.trimEnd('/')}/repos/${urlEncode(owner)}/${urlEncode(repo)}/contents/$encodedPath"

    val getResp = executeHttp(
      url = "$contentsUrl?ref=${urlEncode(branch)}",
      method = "GET",
      headers = githubHeaders(token),
    )
    val existingSha = if (getResp.code in 200..299) {
      runCatching { JSONObject(getResp.body).optString("sha") }.getOrDefault("")
    } else {
      ""
    }

    val payloadB64 = Base64.encodeToString(envelope.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    val putBody = JSONObject().apply {
      put("message", "DeviceGuard - APK Builder cloud backup (${bundle.checksumSha256.take(8)})")
      put("content", payloadB64)
      put("branch", branch)
      if (existingSha.isNotBlank()) put("sha", existingSha)
    }

    val putResp = executeHttp(
      url = contentsUrl,
      method = "PUT",
      headers = githubHeaders(token),
      body = putBody.toString(),
    )
    if (putResp.code !in 200..299) {
      error("GitHub repo commit failed (HTTP ${putResp.code}): ${extractErrorMessage(putResp.body)}")
    }
    return CloudPushResult(
      summary = "Committed to $owner/$repo ($branch:$relPath • SHA-256 ${bundle.checksumSha256.take(8)}).",
      remoteLocation = "$owner/$repo/$relPath",
    )
  }

  private fun pullGitHubRepo(settings: UserSettings): CloudPullResult {
    val token = settings.githubToken.trim()
    if (token.isEmpty()) error("Enter your GitHub Personal Access Token.")
    val (owner, repo) = parseOwnerRepo(settings.githubRepoOwnerSlashName)
    val branch = settings.githubRepoBranch.trim().ifBlank { "main" }
    val relPath = settings.githubRepoPath.trim().trimStart('/').ifBlank { "backups/$GIST_FILENAME" }
    val encodedPath = relPath.split('/').filter { it.isNotBlank() }.joinToString("/") { urlEncode(it) }
    val contentsUrl = "${githubApiBase.trimEnd('/')}/repos/${urlEncode(owner)}/${urlEncode(repo)}/contents/$encodedPath?ref=${urlEncode(branch)}"

    val resp = executeHttp(url = contentsUrl, method = "GET", headers = githubHeaders(token))
    if (resp.code !in 200..299) {
      error("Could not read $owner/$repo/$relPath (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    val json = JSONObject(resp.body)
    val b64 = json.optString("content").replace("\n", "").replace("\r", "")
    val raw = if (b64.isNotBlank()) {
      String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
    } else {
      val downloadUrl = json.optString("download_url")
      if (downloadUrl.isBlank()) error("GitHub repo file has no readable content.")
      val dl = executeHttp(url = downloadUrl, method = "GET", headers = githubHeaders(token))
      if (dl.code !in 200..299) error("Failed to download backup file (HTTP ${dl.code}).")
      dl.body
    }
    return CloudPullResult(
      rawJson = raw,
      summary = "Pulled backup from $owner/$repo ($relPath)",
    )
  }

  // ---- WebDAV (Nextcloud / OwnCloud / Synology / Generic WebDAV) ----

  private fun normalizeWebDavUrl(raw: String): String {
    var url = raw.trim()
    if (url.isEmpty()) error("Enter a WebDAV server or file URL first.")
    if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) {
      url = "https://$url"
    }
    return if (url.endsWith("/")) "$url$GIST_FILENAME" else url
  }

  private fun webDavHeaders(settings: UserSettings): Map<String, String> {
    val map = LinkedHashMap<String, String>()
    val user = settings.customCloudUsername.trim()
    val secret = settings.customCloudSecret.trim()
    if (user.isNotEmpty()) {
      val creds = Base64.encodeToString("$user:$secret".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
      map["Authorization"] = "Basic $creds"
    } else if (secret.isNotEmpty()) {
      map["Authorization"] = "Bearer $secret"
    }
    return map
  }

  private fun testWebDav(settings: UserSettings): CloudTestResult {
    val url = normalizeWebDavUrl(settings.customCloudUrl)
    val resp = executeHttp(url = url, method = "OPTIONS", headers = webDavHeaders(settings))
    val ok = resp.code in 200..299 || resp.code == 404 // 404 on exact target file URL before first upload is normal
    if (!ok) {
      error("WebDAV test failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    return CloudTestResult(ok = true, detail = "WebDAV server reachable (HTTP ${resp.code})")
  }

  private fun pushWebDav(
    settings: UserSettings,
    envelope: String,
    bundle: BackupPayloadBundle,
  ): CloudPushResult {
    val url = normalizeWebDavUrl(settings.customCloudUrl)
    val resp = executeHttp(
      url = url,
      method = "PUT",
      headers = webDavHeaders(settings) + mapOf("Content-Type" to "application/json; charset=utf-8"),
      body = envelope,
    )
    if (resp.code !in 200..299) {
      error("WebDAV upload failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    return CloudPushResult(
      summary = "Uploaded to WebDAV (HTTP ${resp.code} • SHA-256 ${bundle.checksumSha256.take(8)}).",
      remoteLocation = url,
    )
  }

  private fun pullWebDav(settings: UserSettings): CloudPullResult {
    val url = normalizeWebDavUrl(settings.customCloudUrl)
    val resp = executeHttp(url = url, method = "GET", headers = webDavHeaders(settings))
    if (resp.code !in 200..299) {
      error("WebDAV restore failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    return CloudPullResult(rawJson = resp.body, summary = "Downloaded backup from WebDAV.")
  }

  // ---- Supabase REST (PostgREST) ----

  private fun supabaseParts(settings: UserSettings): Triple<String, String, String> {
    var base = settings.customCloudUrl.trim().trimEnd('/')
    if (base.isEmpty()) error("Enter your Supabase Project URL (e.g. https://yourproject.supabase.co).")
    if (!base.startsWith("https://", ignoreCase = true) && !base.startsWith("http://", ignoreCase = true)) {
      base = "https://$base"
    }
    val table = settings.customCloudUsername.trim()
      .replace(Regex("[^A-Za-z0-9_]"), "")
      .ifBlank { "deviceguard_backups" }
    val slot = settings.customCloudSlotOrHeader.trim().ifBlank { "primary" }
    return Triple(base, table, slot)
  }

  private fun supabaseHeaders(secret: String): Map<String, String> {
    val cleanKey = secret.trim()
    if (cleanKey.isEmpty()) error("Enter your Supabase anon or service_role API key.")
    return mapOf(
      "apikey" to cleanKey,
      "Authorization" to "Bearer $cleanKey",
      "Content-Type" to "application/json; charset=utf-8",
    )
  }

  private fun testSupabase(settings: UserSettings): CloudTestResult {
    val (base, table, _) = supabaseParts(settings)
    val resp = executeHttp(
      url = "$base/rest/v1/$table?select=slot_id&limit=1",
      method = "GET",
      headers = supabaseHeaders(settings.customCloudSecret),
    )
    if (resp.code !in 200..299) {
      error("Supabase check failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    return CloudTestResult(ok = true, detail = "Connected to Supabase table '$table'")
  }

  private fun pushSupabase(
    settings: UserSettings,
    envelope: String,
    bundle: BackupPayloadBundle,
  ): CloudPushResult {
    val (base, table, slot) = supabaseParts(settings)
    val row = JSONObject().apply {
      put("slot_id", slot)
      put("app_name", "DeviceGuard - APK Builder")
      put("checksum_sha256", bundle.checksumSha256)
      put("updated_at_millis", System.currentTimeMillis())
      put("payload_json", envelope)
    }
    val resp = executeHttp(
      url = "$base/rest/v1/$table?on_conflict=slot_id",
      method = "POST",
      headers = supabaseHeaders(settings.customCloudSecret) + mapOf(
        "Prefer" to "resolution=merge-duplicates,return=minimal",
      ),
      body = row.toString(),
    )
    if (resp.code !in 200..299) {
      error("Supabase upsert failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    return CloudPushResult(
      summary = "Synced to Supabase '$table' (slot '$slot' • SHA-256 ${bundle.checksumSha256.take(8)}).",
      remoteLocation = "$base/$table/$slot",
    )
  }

  private fun pullSupabase(settings: UserSettings): CloudPullResult {
    val (base, table, slot) = supabaseParts(settings)
    val resp = executeHttp(
      url = "$base/rest/v1/$table?slot_id=eq.${urlEncode(slot)}&select=payload_json,checksum_sha256&limit=1",
      method = "GET",
      headers = supabaseHeaders(settings.customCloudSecret),
    )
    if (resp.code !in 200..299) {
      error("Supabase fetch failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    val trimmed = resp.body.trim()
    val payload = if (trimmed.startsWith("[")) {
      val arr = JSONArray(trimmed)
      val first = arr.optJSONObject(0) ?: error("No backup row found for slot '$slot' in '$table'.")
      first.optString("payload_json").ifBlank { first.toString() }
    } else {
      trimmed
    }
    return CloudPullResult(rawJson = payload, summary = "Pulled slot '$slot' from Supabase '$table'.")
  }

  // ---- Custom HTTPS REST Endpoint ----

  private fun normalizeCustomUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) error("Enter your Custom HTTPS endpoint URL.")
    return if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
      trimmed
    } else {
      "https://$trimmed"
    }
  }

  private fun customRestHeaders(settings: UserSettings): Map<String, String> {
    val map = LinkedHashMap<String, String>()
    val secret = settings.customCloudSecret.trim()
    val headerName = settings.customCloudSlotOrHeader.trim().replace(Regex("[\r\n:]"), "")
    if (secret.isNotEmpty()) {
      if (headerName.isBlank() || headerName.equals("primary", ignoreCase = true)) {
        map["Authorization"] = "Bearer $secret"
      } else {
        map[headerName] = secret
      }
    }
    return map
  }

  private fun testCustomRest(settings: UserSettings): CloudTestResult {
    val url = normalizeCustomUrl(settings.customCloudUrl)
    val resp = executeHttp(url = url, method = "HEAD", headers = customRestHeaders(settings))
    val code = if (resp.code == 405) {
      executeHttp(url = url, method = "GET", headers = customRestHeaders(settings)).code
    } else {
      resp.code
    }
    if (code !in 200..299 && code != 404) {
      error("Custom HTTPS endpoint returned HTTP $code")
    }
    return CloudTestResult(ok = true, detail = "Endpoint reachable (HTTP $code)")
  }

  private fun pushCustomRest(
    settings: UserSettings,
    envelope: String,
    bundle: BackupPayloadBundle,
  ): CloudPushResult {
    val url = normalizeCustomUrl(settings.customCloudUrl)
    val headers = customRestHeaders(settings) + mapOf("Content-Type" to "application/json; charset=utf-8")
    var resp = executeHttp(url = url, method = "PUT", headers = headers, body = envelope)
    if (resp.code == 405) {
      resp = executeHttp(url = url, method = "POST", headers = headers, body = envelope)
    }
    if (resp.code !in 200..299) {
      error("Custom HTTPS upload failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    return CloudPushResult(
      summary = "Pushed to Custom HTTPS endpoint (HTTP ${resp.code} • SHA-256 ${bundle.checksumSha256.take(8)}).",
      remoteLocation = url,
    )
  }

  private fun pullCustomRest(settings: UserSettings): CloudPullResult {
    val url = normalizeCustomUrl(settings.customCloudUrl)
    val resp = executeHttp(url = url, method = "GET", headers = customRestHeaders(settings))
    if (resp.code !in 200..299) {
      error("Custom HTTPS fetch failed (HTTP ${resp.code}): ${extractErrorMessage(resp.body)}")
    }
    val unwrapped = runCatching {
      val obj = JSONObject(resp.body)
      when {
        obj.has("payload_json") -> obj.optString("payload_json")
        obj.has("snapshot") -> obj.opt("snapshot")?.toString() ?: resp.body
        else -> resp.body
      }
    }.getOrDefault(resp.body)
    return CloudPullResult(rawJson = unwrapped, summary = "Fetched backup from Custom HTTPS endpoint.")
  }

  // ---- HTTP Transport ----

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
      connectTimeout = CONNECT_TIMEOUT_MS
      readTimeout = READ_TIMEOUT_MS
      instanceFollowRedirects = true
      headers.forEach { (k, v) -> setRequestProperty(k, v) }
      if (body != null) {
        doOutput = true
      }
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
    return runCatching {
      val obj = JSONObject(body)
      obj.optString("message").ifBlank { obj.optString("error") }.ifBlank { obj.optString("hint") }
    }.getOrDefault("").ifBlank { body.take(180).replace('\n', ' ') }
  }

  private fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
