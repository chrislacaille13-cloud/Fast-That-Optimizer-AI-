package com.example.core.builder

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class DetectedProjectType(val displayName: String) {
  ANDROID_GRADLE("Android Native (Gradle)"),
  FLUTTER("Flutter"),
  REACT_NATIVE("React Native / Expo"),
  WEB_HTML("Web / HTML / PWA"),
  PREBUILT_APK("Contains Pre-Built APK/AAB"),
  UNKNOWN("Unknown / General ZIP"),
}

data class ZipAuditIssue(
  val severity: String, // "BLOCKER", "WARN", "OK"
  val title: String,
  val detail: String,
  val fixHint: String,
)

data class ZipProjectAnalysis(
  val fileName: String,
  val sizeBytes: Long,
  val sha256: String,
  val totalEntries: Int,
  val projectType: DetectedProjectType,
  val applicationId: String?,
  val namespace: String?,
  val firebasePackages: List<String>,
  val minSdk: String?,
  val targetSdk: String?,
  val compileSdk: String?,
  val hasGradlew: Boolean,
  val hasIndexHtml: Boolean,
  val prebuiltApks: List<String>,
  val issues: List<ZipAuditIssue>,
  val workflowYaml: String,
  val readmeText: String,
  val termuxBuildScript: String,
  val readyForBuild: Boolean,
) {
  fun toSummaryText(): String = buildString {
    appendLine("DeviceGuard - APK Builder ZIP → APK Analysis Report")
    appendLine("ZIP File: $fileName ($sizeBytes bytes)")
    appendLine("SHA-256: $sha256")
    appendLine("Detected Type: ${projectType.displayName}")
    appendLine("Entries: $totalEntries • Ready for CI Build: ${if (readyForBuild) "YES" else "NEEDS FIXES"}")
    applicationId?.let { appendLine("applicationId: $it") }
    namespace?.let { appendLine("namespace: $it") }
    if (firebasePackages.isNotEmpty()) {
      appendLine("google-services.json package(s): ${firebasePackages.joinToString(", ")}")
    }
    if (minSdk != null || targetSdk != null || compileSdk != null) {
      appendLine("SDKs: minSdk=${minSdk ?: "?"} targetSdk=${targetSdk ?: "?"} compileSdk=${compileSdk ?: "?"}")
    }
    if (prebuiltApks.isNotEmpty()) {
      appendLine("Pre-built APKs/AABs: ${prebuiltApks.joinToString(", ")}")
    }
    appendLine()
    appendLine("Checks & Blockers:")
    issues.forEach { i ->
      appendLine("[${i.severity}] ${i.title}: ${i.detail}")
      appendLine("  Fix: ${i.fixHint}")
    }
  }
}

class ZipProjectAnalyzer(private val context: Context) {

  suspend fun analyzeZip(uri: Uri, displayNameOverride: String? = null): ZipProjectAnalysis = withContext(Dispatchers.IO) {
    val fileName = displayNameOverride?.takeIf { it.isNotBlank() } ?: queryDisplayName(uri) ?: "project.zip"
    val digest = MessageDigest.getInstance("SHA-256")
    var totalBytes = 0L
    var entryCount = 0

    var hasSettingsGradle = false
    var hasAppBuildGradle = false
    var hasGradlew = false
    var hasDebugKeystore = false
    var hasManifest = false
    var hasGoogleServices = false
    var hasPubspec = false
    var hasPackageJson = false
    var hasIndexHtml = false
    val prebuiltApks = mutableListOf<String>()

    var appBuildGradleText = ""
    var googleServicesText = ""
    var packageJsonText = ""
    var manifestText = ""

    openInputStreamForUri(uri)?.use { raw ->
      val buf = ByteArray(8192)
      while (true) {
        val r = raw.read(buf)
        if (r <= 0) break
        digest.update(buf, 0, r)
        totalBytes += r
        if (totalBytes > 120L * 1024L * 1024L) break
      }
    } ?: throw IllegalStateException("Could not open the selected ZIP file.")

    openInputStreamForUri(uri)?.use { raw ->
      ZipInputStream(raw).use { zis ->
        while (entryCount < 3000) {
          val entry = zis.nextEntry ?: break
          entryCount++
          val path = entry.name.replace('\\', '/')
          val lower = path.lowercase(Locale.US)
          val fileOnly = lower.substringAfterLast('/')

          when {
            fileOnly == "settings.gradle" || fileOnly == "settings.gradle.kts" -> hasSettingsGradle = true
            lower.endsWith("app/build.gradle") || lower.endsWith("app/build.gradle.kts") -> {
              hasAppBuildGradle = true
              if (appBuildGradleText.isEmpty()) appBuildGradleText = readUtf8Bounded(zis, 128 * 1024)
            }
            fileOnly == "gradlew" -> hasGradlew = true
            fileOnly == "debug.keystore" -> hasDebugKeystore = true
            fileOnly == "androidmanifest.xml" -> {
              hasManifest = true
              if (manifestText.isEmpty() && lower.contains("main/")) {
                manifestText = readUtf8Bounded(zis, 64 * 1024)
              }
            }
            fileOnly == "google-services.json" -> {
              hasGoogleServices = true
              if (googleServicesText.isEmpty()) googleServicesText = readUtf8Bounded(zis, 64 * 1024)
            }
            fileOnly == "pubspec.yaml" -> hasPubspec = true
            fileOnly == "package.json" && !lower.contains("node_modules/") -> {
              hasPackageJson = true
              if (packageJsonText.isEmpty()) packageJsonText = readUtf8Bounded(zis, 64 * 1024)
            }
            fileOnly == "index.html" -> hasIndexHtml = true
            lower.endsWith(".apk") || lower.endsWith(".aab") -> prebuiltApks += path
          }
          zis.closeEntry()
        }
      }
    }

    val sha256 = digest.digest().joinToString("") { "%02x".format(it) }

    val projectType = when {
      prebuiltApks.isNotEmpty() -> DetectedProjectType.PREBUILT_APK
      hasPubspec -> DetectedProjectType.FLUTTER
      hasPackageJson && (packageJsonText.contains("\"react-native\"") || packageJsonText.contains("\"expo\"")) ->
        DetectedProjectType.REACT_NATIVE
      hasAppBuildGradle || (hasSettingsGradle && hasManifest) -> DetectedProjectType.ANDROID_GRADLE
      hasIndexHtml || (hasPackageJson && !hasAppBuildGradle) -> DetectedProjectType.WEB_HTML
      else -> DetectedProjectType.UNKNOWN
    }

    val applicationId = Regex("""applicationId\s*[=:]?\s*["']([^"']+)["']""")
      .find(appBuildGradleText)?.groupValues?.getOrNull(1)
    val namespace = Regex("""namespace\s*[=:]?\s*["']([^"']+)["']""")
      .find(appBuildGradleText)?.groupValues?.getOrNull(1)
    val minSdk = Regex("""minSdk(?:Version)?\s*[=:]?\s*(?:release\()?(\d+)""")
      .find(appBuildGradleText)?.groupValues?.getOrNull(1)
    val targetSdk = Regex("""targetSdk(?:Version)?\s*[=:]?\s*(?:release\()?(\d+)""")
      .find(appBuildGradleText)?.groupValues?.getOrNull(1)
    val compileSdk = Regex("""compileSdk(?:Version)?\s*(?:=|\s)\s*(?:\{\s*version\s*=\s*release\()?(\d+)""")
      .find(appBuildGradleText)?.groupValues?.getOrNull(1)

    val firebasePackages = Regex(""""package_name"\s*:\s*"([^"]+)"""")
      .findAll(googleServicesText)
      .map { it.groupValues[1] }
      .distinct()
      .toList()

    val issues = mutableListOf<ZipAuditIssue>()

    when (projectType) {
      DetectedProjectType.ANDROID_GRADLE -> {
        if (hasGoogleServices && applicationId != null && firebasePackages.isNotEmpty() && applicationId !in firebasePackages) {
          issues += ZipAuditIssue(
            severity = "BLOCKER",
            title = "google-services.json Package Mismatch",
            detail = "applicationId '$applicationId' does not match google-services.json (${firebasePackages.joinToString(", ")}).",
            fixHint = "Set your builder/Gradle applicationId to '${firebasePackages.first()}' OR register '$applicationId' in Firebase Console.",
          )
        }
        if (!hasGradlew) {
          issues += ZipAuditIssue(
            severity = "WARN",
            title = "Missing Gradle Wrapper (gradlew)",
            detail = "No gradlew script was found inside the ZIP archive.",
            fixHint = "Use the included GitHub Actions workflow with gradle/actions/setup-gradle or run 'gradle wrapper'.",
          )
        } else {
          issues += ZipAuditIssue(
            severity = "OK",
            title = "Gradle Wrapper Present",
            detail = "gradlew found and ready for CI build execution.",
            fixHint = "Ensure chmod +x gradlew runs on Linux runners.",
          )
        }
        if (!hasDebugKeystore) {
          issues += ZipAuditIssue(
            severity = "WARN",
            title = "No debug.keystore in ZIP",
            detail = "Release/debug signing configs may fail if debug.keystore is referenced.",
            fixHint = "The generated workflow auto-creates a fresh debug keystore if missing.",
          )
        }
        if (applicationId == null) {
          issues += ZipAuditIssue(
            severity = "WARN",
            title = "applicationId Not Detected",
            detail = "Could not parse applicationId from app/build.gradle(.kts).",
            fixHint = "Double check app/build.gradle.kts defaultConfig block.",
          )
        }
      }

      DetectedProjectType.WEB_HTML -> {
        if (!hasIndexHtml) {
          issues += ZipAuditIssue(
            severity = "BLOCKER",
            title = "Missing index.html",
            detail = "Web-to-APK tools require an index.html file at the archive root.",
            fixHint = "Add index.html at root OR use a native Android Gradle build instead of a web-to-APK converter.",
          )
        } else {
          issues += ZipAuditIssue(
            severity = "OK",
            title = "index.html Found",
            detail = "Ready to wrap as a PWA/WebView APK via PWABuilder or Capacitor.",
            fixHint = "Upload to a free host or run Capacitor build in GitHub Actions.",
          )
        }
      }

      DetectedProjectType.PREBUILT_APK -> {
        issues += ZipAuditIssue(
          severity = "OK",
          title = "Pre-Built APK/AAB Already Inside",
          detail = "Found ${prebuiltApks.size} binary artifact(s): ${prebuiltApks.take(3).joinToString(", ")}.",
          fixHint = "Extract the APK and scan it directly with the Virus Scanner tab before installing.",
        )
      }

      DetectedProjectType.FLUTTER -> {
        issues += ZipAuditIssue(
          severity = "OK",
          title = "Flutter Project Detected",
          detail = "Found pubspec.yaml. Tailored Flutter APK workflow generated.",
          fixHint = "Push to GitHub and run the included build-apk.yml workflow.",
        )
      }

      DetectedProjectType.REACT_NATIVE -> {
        issues += ZipAuditIssue(
          severity = "OK",
          title = "React Native / Expo Detected",
          detail = "Found package.json with React Native/Expo dependencies.",
          fixHint = "Use the included workflow or Expo EAS Build free tier.",
        )
      }

      DetectedProjectType.UNKNOWN -> {
        issues += ZipAuditIssue(
          severity = "BLOCKER",
          title = "Unrecognized Project Structure",
          detail = "No build.gradle, pubspec.yaml, package.json, or index.html was detected.",
          fixHint = "Make sure you zipped the project source folder itself rather than an empty/nested folder.",
        )
      }
    }

    val workflowYaml = buildWorkflowYaml(projectType, hasGradlew)
    val readmeText = buildReadmeText(fileName, projectType, applicationId, firebasePackages, issues)
    val termuxBuildScript = buildTermuxScript(fileName, projectType, hasGradlew)
    val ready = issues.none { it.severity == "BLOCKER" }

    ZipProjectAnalysis(
      fileName = fileName,
      sizeBytes = totalBytes,
      sha256 = sha256,
      totalEntries = entryCount,
      projectType = projectType,
      applicationId = applicationId,
      namespace = namespace,
      firebasePackages = firebasePackages,
      minSdk = minSdk,
      targetSdk = targetSdk,
      compileSdk = compileSdk,
      hasGradlew = hasGradlew,
      hasIndexHtml = hasIndexHtml,
      prebuiltApks = prebuiltApks,
      issues = issues,
      workflowYaml = workflowYaml,
      readmeText = readmeText,
      termuxBuildScript = termuxBuildScript,
      readyForBuild = ready,
    )
  }

  suspend fun copyFileToUri(source: File, destinationUri: Uri) = withContext(Dispatchers.IO) {
    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
      source.inputStream().use { input -> input.copyTo(out) }
    } ?: throw IllegalStateException("Could not open destination file for saving APK.")
  }

  suspend fun writeBuildKitZip(
    analysis: ZipProjectAnalysis,
    destinationUri: Uri,
  ) = withContext(Dispatchers.IO) {
    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
      ZipOutputStream(out).use { zos ->
        writeZipTextEntry(zos, ".github/workflows/build-apk.yml", analysis.workflowYaml)
        writeZipTextEntry(zos, "build-apk-local.sh", analysis.termuxBuildScript)
        writeZipTextEntry(zos, "README-BUILD.txt", analysis.readmeText)
        writeZipTextEntry(zos, "project-audit.txt", analysis.toSummaryText())
      }
    } ?: throw IllegalStateException("Could not open destination file for saving.")
  }

  suspend fun createShareableBuildKitFile(analysis: ZipProjectAnalysis): File =
    withContext(Dispatchers.IO) {
      val dir = File(context.cacheDir, "shared_kits").apply { mkdirs() }
      val safeBase = analysis.fileName
        .removeSuffix(".zip")
        .replace(Regex("[^a-zA-Z0-9_-]"), "_")
        .take(40)
        .ifBlank { "project" }
      val outFile = File(dir, "${safeBase}-apk-build-kit.zip")
      FileOutputStream(outFile).use { fos ->
        ZipOutputStream(fos).use { zos ->
          writeZipTextEntry(zos, ".github/workflows/build-apk.yml", analysis.workflowYaml)
          writeZipTextEntry(zos, "build-apk-local.sh", analysis.termuxBuildScript)
          writeZipTextEntry(zos, "README-BUILD.txt", analysis.readmeText)
          writeZipTextEntry(zos, "project-audit.txt", analysis.toSummaryText())
        }
      }
      outFile
    }

  private fun buildTermuxScript(
    fileName: String,
    type: DetectedProjectType,
    hasGradlew: Boolean,
  ): String {
    val safeZip = fileName.ifBlank { "project.zip" }
    return when (type) {
      DetectedProjectType.FLUTTER -> """
        #!/usr/bin/env bash
        set -e
        # Run in Termux PRoot Ubuntu/Debian or Linux PC (NOT the built-in VM terminal)
        unzip -o "$safeZip" -d ./src_build
        cd ./src_build
        if [ ! -f pubspec.yaml ]; then cd "$(find . -maxdepth 2 -name pubspec.yaml -printf '%h\n' | head -n1)"; fi
        flutter pub get
        flutter build apk --debug
        cp build/app/outputs/flutter-apk/app-debug.apk ~/storage/downloads/app-debug.apk 2>/dev/null || true
        echo "APK built at build/app/outputs/flutter-apk/app-debug.apk"
      """.trimIndent()

      DetectedProjectType.REACT_NATIVE -> """
        #!/usr/bin/env bash
        set -e
        # Run in Termux PRoot Ubuntu/Debian or Linux PC with Node.js, OpenJDK 17 & Android SDK (NOT the built-in VM terminal)
        unzip -o "$safeZip" -d ./src_build
        cd ./src_build
        if [ ! -f package.json ]; then cd "$(find . -maxdepth 2 -name package.json -printf '%h\n' | head -n1)"; fi
        npm install
        cd android && chmod +x gradlew && ./gradlew assembleDebug --no-daemon
        echo "APK built inside android/app/build/outputs/apk/debug/"
      """.trimIndent()

      else -> {
        val gradleCmd = if (hasGradlew) "chmod +x gradlew && ./gradlew assembleDebug --no-daemon" else "gradle assembleDebug --no-daemon"
        """
          #!/usr/bin/env bash
          set -e
          # Run in Termux / PRoot Ubuntu / Linux PC (NOT the built-in VM terminal)
          # Prereqs in Termux/PRoot: pkg install -y openjdk-17 unzip wget gradle
          mkdir -p ./src_build && unzip -o "$safeZip" -d ./src_build
          cd ./src_build
          if [ ! -d app ]; then cd "$(find . -maxdepth 2 -name settings.gradle* -printf '%h\n' | head -n1)"; fi
          if [ ! -f debug.keystore ]; then
            keytool -genkeypair -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
          fi
          $gradleCmd
          find . -path "*/outputs/apk/*.apk" -exec ls -lh {} \;
        """.trimIndent()
      }
    }
  }

  private fun buildWorkflowYaml(type: DetectedProjectType, hasGradlew: Boolean): String =
    when (type) {
      DetectedProjectType.FLUTTER -> """
        name: Build Flutter APK
        on:
          workflow_dispatch:
          push:
            branches: [ main, master ]
        jobs:
          build:
            runs-on: ubuntu-latest
            steps:
              - uses: actions/checkout@v4
              - uses: actions/setup-java@v4
                with:
                  distribution: temurin
                  java-version: '17'
              - uses: subosito/flutter-action@v2
                with:
                  channel: stable
              - run: flutter pub get
              - run: flutter build apk --debug
              - uses: actions/upload-artifact@v4
                with:
                  name: app-debug-apk
                  path: build/app/outputs/flutter-apk/app-debug.apk
      """.trimIndent()

      DetectedProjectType.REACT_NATIVE -> """
        name: Build React Native Android APK
        on:
          workflow_dispatch:
        jobs:
          build:
            runs-on: ubuntu-latest
            steps:
              - uses: actions/checkout@v4
              - uses: actions/setup-node@v4
                with:
                  node-version: '20'
              - uses: actions/setup-java@v4
                with:
                  distribution: temurin
                  java-version: '17'
              - run: npm install
              - run: cd android && chmod +x gradlew && ./gradlew assembleDebug
              - uses: actions/upload-artifact@v4
                with:
                  name: app-debug-apk
                  path: android/app/build/outputs/apk/debug/*.apk
      """.trimIndent()

      else -> {
        val gradleCmd = if (hasGradlew) {
          "chmod +x gradlew && ./gradlew assembleDebug --no-daemon --stacktrace"
        } else {
          "gradle assembleDebug --no-daemon --stacktrace"
        }
        val gradleSetupBlock = if (hasGradlew) {
          "          - uses: gradle/actions/setup-gradle@v4"
        } else {
          """
          - uses: gradle/actions/setup-gradle@v4
            with:
              gradle-version: '8.9'
          """.trimIndent().prependIndent("          ")
        }
        """
          name: Build Android APK
          on:
            workflow_dispatch:
            push:
              branches: [ main, master ]
          jobs:
            build-apk:
              runs-on: ubuntu-latest
              steps:
                - uses: actions/checkout@v4
                - uses: actions/setup-java@v4
                  with:
                    distribution: temurin
                    java-version: '17'
                - uses: android-actions/setup-android@v3
                - name: Ensure debug keystore exists
                  run: |
                    if [ ! -f debug.keystore ]; then
                      keytool -genkey -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
                    fi
                - name: Ensure AndroidX enabled
                  run: |
                    if [ ! -f gradle.properties ]; then
                      printf "org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\n" > gradle.properties
                    elif ! grep -q "android.useAndroidX" gradle.properties; then
                      printf "\nandroid.useAndroidX=true\n" >> gradle.properties
                    fi
${gradleSetupBlock}
                - name: Build Debug APK
                  run: $gradleCmd
                - uses: actions/upload-artifact@v4
                  with:
                    name: compiled-apk
                    path: app/build/outputs/apk/**/*.apk
        """.trimIndent()
      }
    }

  private fun buildReadmeText(
    fileName: String,
    type: DetectedProjectType,
    appId: String?,
    firebasePkgs: List<String>,
    issues: List<ZipAuditIssue>,
  ): String = buildString {
    appendLine("DeviceGuard - APK Builder APK Build Kit")
    appendLine("=========================")
    appendLine("Source ZIP: $fileName")
    appendLine("Detected Project Type: ${type.displayName}")
    appId?.let { appendLine("Detected applicationId: $it") }
    if (firebasePkgs.isNotEmpty()) {
      appendLine("Firebase google-services.json client(s): ${firebasePkgs.joinToString(", ")}")
    }
    appendLine()
    appendLine("WHY THIS KIT EXISTS")
    appendLine("Android prevents normal phone apps from running the full Gradle / AAPT2 / D8")
    appendLine("compiler toolchain locally. This kit automates compiling your ZIP into a real")
    appendLine("installable .apk in the cloud for free using GitHub Actions.")
    appendLine()
    appendLine("HOW TO GET YOUR APK (FREE IN BROWSER)")
    appendLine("1. Create a new repository on GitHub.")
    appendLine("2. Extract your project ZIP and upload its contents + this Build Kit's")
    appendLine("   '.github/workflows/build-apk.yml' file into the repo.")
    appendLine("3. Open the 'Actions' tab on GitHub and click 'Run workflow'.")
    appendLine("4. When finished, download the 'compiled-apk' artifact containing your .apk!")
    appendLine()
    if (issues.isNotEmpty()) {
      appendLine("PRE-BUILD AUDIT FINDINGS")
      issues.forEach { i ->
        appendLine("- [${i.severity}] ${i.title}: ${i.detail}")
        appendLine("  Fix: ${i.fixHint}")
      }
    }
  }

  private fun writeZipTextEntry(zos: ZipOutputStream, entryName: String, content: String) {
    zos.putNextEntry(ZipEntry(entryName))
    zos.write(content.toByteArray(Charsets.UTF_8))
    zos.closeEntry()
  }

  private fun readUtf8Bounded(zis: ZipInputStream, maxBytes: Int): String {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(4096)
    var remaining = maxBytes
    while (remaining > 0) {
      val r = zis.read(buf, 0, minOf(buf.size, remaining))
      if (r <= 0) break
      out.write(buf, 0, r)
      remaining -= r
    }
    return out.toString(Charsets.UTF_8.name())
  }

  private fun openInputStreamForUri(uri: Uri) =
    if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
      val f = File(uri.path!!)
      if (f.isFile && f.canRead()) FileInputStream(f) else null
    } else {
      context.contentResolver.openInputStream(uri)
    }

  private fun queryDisplayName(uri: Uri): String? = runCatching {
    if (uri.scheme == "file") {
      uri.lastPathSegment?.substringAfterLast('/')
    } else {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      } ?: uri.lastPathSegment?.substringAfterLast('/')
    }
  }.getOrNull()
}
