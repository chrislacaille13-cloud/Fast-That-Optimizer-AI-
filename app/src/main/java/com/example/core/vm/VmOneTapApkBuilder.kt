package com.example.core.vm

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class VmSandboxZipRef(
  val vmId: String,
  val vmName: String,
  val virtualPath: String,
  val fileName: String,
  val file: File,
  val sizeBytes: Long,
  val lastModified: Long,
)

data class VmExtractedApk(
  val name: String,
  val virtualPath: String,
  val file: File,
  val sizeBytes: Long,
  val sha256Prefix: String,
)

data class VmOneTapApkResult(
  val vmId: String,
  val vmName: String,
  val sourceZipFile: File,
  val sourceZipName: String,
  val sourceZipVirtualPath: String,
  val projectKind: String,
  val isAndroidGradle: Boolean,
  val applicationId: String?,
  val hasSettingsGradle: Boolean,
  val hasGradlew: Boolean,
  val hasManifest: Boolean,
  val hasGoogleServices: Boolean,
  val hasGradleProperties: Boolean,
  val entryCount: Int,
  val extractedApks: List<VmExtractedApk>,
  val generatedScriptFile: File?,
  val generatedScriptVirtualPath: String?,
  val generatedScriptText: String?,
  val generatedWorkflowVirtualPath: String?,
  val summaryText: String,
)

object VmOneTapApkBuilder {

  suspend fun findSandboxZips(
    workspaceManager: VmWorkspaceManager,
    instances: List<VmInstance>,
  ): List<VmSandboxZipRef> = withContext(Dispatchers.IO) {
    val results = mutableListOf<VmSandboxZipRef>()
    val seen = HashSet<String>()
    instances.forEach { vm ->
      val dirs = listOfNotNull(
        workspaceManager.resolveSafeFile(vm.id, "/apps", "."),
        workspaceManager.resolveSafeFile(vm.id, "/home/user", "."),
        workspaceManager.resolveSafeFile(vm.id, "/storage/imports", "."),
      )
      dirs.forEach { dir ->
        dir.listFiles().orEmpty()
          .filter { it.isFile && it.name.lowercase(Locale.US).endsWith(".zip") }
          .forEach { f ->
            val key = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
            if (seen.add(key)) {
              results.add(
                VmSandboxZipRef(
                  vmId = vm.id,
                  vmName = vm.name,
                  virtualPath = workspaceManager.toVirtualPath(vm.id, f),
                  fileName = f.name,
                  file = f,
                  sizeBytes = f.length(),
                  lastModified = f.lastModified(),
                ),
              )
            }
          }
      }
    }
    results.sortedByDescending { it.lastModified }.take(8)
  }

  suspend fun runFromUri(
    workspaceManager: VmWorkspaceManager,
    vm: VmInstance,
    uri: Uri,
  ): Result<VmOneTapApkResult> = withContext(Dispatchers.IO) {
    val imported = workspaceManager.importUriIntoVm(vm.id, uri)
      .getOrElse { return@withContext Result.failure(it) }
    val zipFile = workspaceManager.resolveSafeFile(vm.id, "/", imported.virtualPath)
      ?: return@withContext Result.failure(IllegalStateException("Imported ZIP could not be resolved inside VM."))
    runFromZipFile(workspaceManager, vm, zipFile)
  }

  suspend fun runFromZipFile(
    workspaceManager: VmWorkspaceManager,
    vm: VmInstance,
    zipFile: File,
  ): Result<VmOneTapApkResult> = withContext(Dispatchers.IO) {
    runCatching {
      require(zipFile.exists() && zipFile.isFile) { "ZIP file not found: ${zipFile.name}" }
      require(zipFile.name.lowercase(Locale.US).endsWith(".zip")) {
        "Please pick a .zip archive (got ${zipFile.name})."
      }

      var hasGradle = false
      var hasSettingsGradle = false
      var hasGradlew = false
      var hasGradleProperties = false
      var hasManifest = false
      var hasGoogleServices = false
      var hasPubspec = false
      var hasPackageJson = false
      var hasIndexHtml = false
      var applicationId: String? = null
      var entryCount = 0

      val outDir = workspaceManager.resolveSafeFile(vm.id, "/apps", ".") ?: zipFile.parentFile!!
      outDir.mkdirs()
      val extractedApks = mutableListOf<VmExtractedApk>()

      ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
        var entry = zis.nextEntry
        while (entry != null && entryCount < 4000) {
          entryCount++
          val name = entry.name.replace('\\', '/')
          val lower = name.lowercase(Locale.US)
          if (!entry.isDirectory && !name.contains("..")) {
            when {
              lower.endsWith("settings.gradle") || lower.endsWith("settings.gradle.kts") -> hasSettingsGradle = true
              lower.endsWith("gradle.properties") -> hasGradleProperties = true
              lower.endsWith("build.gradle") || lower.endsWith("build.gradle.kts") -> {
                hasGradle = true
                if (applicationId == null && lower.contains("app/")) {
                  val txt = readBoundedBytes(zis, 128_000).toString(Charsets.UTF_8)
                  applicationId = Regex("""applicationId\s*=\s*["']([^"']+)["']""").find(txt)?.groupValues?.get(1)
                    ?: Regex("""applicationId\s+["']([^"']+)["']""").find(txt)?.groupValues?.get(1)
                }
              }
              lower.endsWith("/gradlew") || lower == "gradlew" -> hasGradlew = true
              lower.endsWith("androidmanifest.xml") -> hasManifest = true
              lower.endsWith("google-services.json") -> hasGoogleServices = true
              lower.endsWith("pubspec.yaml") -> hasPubspec = true
              lower.endsWith("package.json") && !lower.contains("node_modules/") -> hasPackageJson = true
              lower.endsWith("index.html") -> hasIndexHtml = true
              lower.endsWith(".apk") -> {
                val baseSafe = name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
                  .ifBlank { "extracted.apk" }
                var safeApk = File(outDir, baseSafe)
                var suffix = 1
                while (safeApk.exists()) {
                  safeApk = File(outDir, "${baseSafe.removeSuffix(".apk")}_$suffix.apk")
                  suffix++
                }
                var copied = 0L
                val cap = 150L * 1024L * 1024L
                FileOutputStream(safeApk).use { fos ->
                  val buf = ByteArray(8192)
                  while (copied < cap) {
                    val r = zis.read(buf)
                    if (r <= 0) break
                    fos.write(buf, 0, r)
                    copied += r
                  }
                }
                val shaPrefix = sha256Prefix(safeApk)
                extractedApks.add(
                  VmExtractedApk(
                    name = safeApk.name,
                    virtualPath = workspaceManager.toVirtualPath(vm.id, safeApk),
                    file = safeApk,
                    sizeBytes = safeApk.length(),
                    sha256Prefix = shaPrefix,
                  ),
                )
              }
            }
          }
          zis.closeEntry()
          entry = zis.nextEntry
        }
      }

      val projectKind = when {
        extractedApks.isNotEmpty() -> "Pre-built APK archive"
        hasGradle -> "Android Gradle project"
        hasPubspec -> "Flutter project"
        hasPackageJson -> "React Native / JS project"
        hasIndexHtml -> "Web / HTML / PWA project"
        else -> "General ZIP archive"
      }

      val sourceVPath = workspaceManager.toVirtualPath(vm.id, zipFile)
      var scriptFile: File? = null
      var scriptVPath: String? = null
      var scriptText: String? = null
      var workflowVPath: String? = null

      if (extractedApks.isEmpty()) {
        val stem = zipFile.name.removeSuffix(".zip").replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "project" }
        val buildDir = workspaceManager.resolveSafeFile(vm.id, "/home/user", "apk-build-$stem")
        if (buildDir != null) {
          buildDir.mkdirs()
          val localScript = buildLocalScript(zipFile.name, hasPubspec, hasPackageJson, hasGradlew)
          val wfDir = File(buildDir, ".github/workflows").apply { mkdirs() }
          val workflow = buildWorkflowYaml(hasGradlew)
          scriptFile = File(buildDir, "build-apk-local.sh").apply { writeText(localScript + "\n", Charsets.UTF_8) }
          val wfFile = File(wfDir, "build-apk.yml").apply { writeText(workflow + "\n", Charsets.UTF_8) }
          scriptVPath = workspaceManager.toVirtualPath(vm.id, scriptFile)
          scriptText = localScript
          workflowVPath = workspaceManager.toVirtualPath(vm.id, wfFile)
        }
      }

      val summary = if (extractedApks.isNotEmpty()) {
        "Extracted ${extractedApks.size} ready APK(s) offline into /apps!"
      } else {
        "Detected $projectKind. Ready to compile via GitHub Cloud in 1 tap — or copy the Termux script."
      }

      VmOneTapApkResult(
        vmId = vm.id,
        vmName = vm.name,
        sourceZipFile = zipFile,
        sourceZipName = zipFile.name,
        sourceZipVirtualPath = sourceVPath,
        projectKind = projectKind,
        isAndroidGradle = hasGradle,
        applicationId = applicationId,
        hasSettingsGradle = hasSettingsGradle,
        hasGradlew = hasGradlew,
        hasManifest = hasManifest,
        hasGoogleServices = hasGoogleServices,
        hasGradleProperties = hasGradleProperties,
        entryCount = entryCount,
        extractedApks = extractedApks,
        generatedScriptFile = scriptFile,
        generatedScriptVirtualPath = scriptVPath,
        generatedScriptText = scriptText,
        generatedWorkflowVirtualPath = workflowVPath,
        summaryText = summary,
      )
    }
  }

  /**
   * Copies an extracted sandbox APK into cache/shared_kits/ so FileProvider can share it safely.
   */
  suspend fun copyForSharing(context: Context, file: File): File = withContext(Dispatchers.IO) {
    val shareDir = File(context.cacheDir, "shared_kits").apply { mkdirs() }
    val dest = File(shareDir, file.name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
    file.copyTo(dest, overwrite = true)
    dest
  }

  private fun buildLocalScript(zipName: String, hasPubspec: Boolean, hasPackageJson: Boolean, hasGradlew: Boolean): String =
    when {
      hasPubspec -> """
        #!/usr/bin/env bash
        set -euo pipefail
        unzip -o "$zipName" -d src_build && cd src_build
        flutter pub get
        flutter build apk --debug
        find . -path "*/outputs/flutter-apk/*.apk" -exec ls -lh {} \;
      """.trimIndent()
      hasPackageJson -> """
        #!/usr/bin/env bash
        set -euo pipefail
        unzip -o "$zipName" -d src_build && cd src_build
        npm install
        npx expo export --platform android || (cd android && ./gradlew assembleDebug)
      """.trimIndent()
      else -> {
        val gradleCmd = if (hasGradlew) "chmod +x ./gradlew && ./gradlew :app:assembleDebug --no-daemon --stacktrace"
        else "gradle :app:assembleDebug --no-daemon --stacktrace"
        """
          #!/usr/bin/env bash
          set -euo pipefail
          unzip -o "$zipName" -d src_build && cd src_build
          if [ ! -f settings.gradle ] && [ ! -f settings.gradle.kts ]; then
            SUB="$(find . -maxdepth 2 \( -name settings.gradle -o -name settings.gradle.kts \) -printf '%h\n' | head -n1)"
            [ -n "${'$'}SUB" ] && cd "${'$'}SUB"
          fi
          if [ ! -f gradle.properties ]; then
            printf 'org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\nandroid.nonTransitiveRClass=true\n' > gradle.properties
          fi
          $gradleCmd
          find . -path "*/outputs/apk/*.apk" -exec ls -lh {} \;
        """.trimIndent()
      }
    }

  private fun buildWorkflowYaml(hasGradlew: Boolean): String = buildString {
    appendLine("name: Build Debug APK")
    appendLine("on: [workflow_dispatch, push]")
    appendLine("jobs:")
    appendLine("  build:")
    appendLine("    runs-on: ubuntu-latest")
    appendLine("    steps:")
    appendLine("      - uses: actions/checkout@v4")
    appendLine("      - uses: actions/setup-java@v4")
    appendLine("        with:")
    appendLine("          distribution: temurin")
    appendLine("          java-version: '17'")
    appendLine("      - uses: android-actions/setup-android@v3")
    if (!hasGradlew) {
      appendLine("      - uses: gradle/actions/setup-gradle@v4")
      appendLine("        with:")
      appendLine("          gradle-version: '8.9'")
    }
    appendLine("      - run: |")
    appendLine("          if [ ! -f gradle.properties ]; then")
    appendLine("            printf 'org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\\nandroid.useAndroidX=true\\nandroid.nonTransitiveRClass=true\\n' > gradle.properties")
    appendLine("          fi")
    if (hasGradlew) {
      appendLine("          chmod +x ./gradlew && ./gradlew :app:assembleDebug --no-daemon --stacktrace")
    } else {
      appendLine("          gradle :app:assembleDebug --no-daemon --stacktrace")
    }
    appendLine("      - uses: actions/upload-artifact@v4")
    appendLine("        with:")
    appendLine("          name: app-debug-apk")
    appendLine("          path: app/build/outputs/apk/debug/*.apk")
  }.trimEnd()

  private fun readBoundedBytes(zis: ZipInputStream, maxBytes: Int): ByteArray {
    val buf = ByteArray(4096)
    var total = 0
    val chunks = mutableListOf<ByteArray>()
    while (total < maxBytes) {
      val r = zis.read(buf, 0, minOf(buf.size, maxBytes - total))
      if (r <= 0) break
      chunks.add(buf.copyOf(r))
      total += r
    }
    val out = ByteArray(total)
    var pos = 0
    chunks.forEach { c ->
      System.arraycopy(c, 0, out, pos, c.size)
      pos += c.size
    }
    return out
  }

  private fun sha256Prefix(file: File): String = runCatching {
    val md = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { fis ->
      val buf = ByteArray(8192)
      while (true) {
        val r = fis.read(buf)
        if (r <= 0) break
        md.update(buf, 0, r)
      }
    }
    md.digest().joinToString("") { "%02x".format(it) }.take(12)
  }.getOrDefault("unknown")
}
