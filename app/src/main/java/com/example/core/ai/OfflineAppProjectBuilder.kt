package com.example.core.ai

import android.content.Context
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class GeneratedAppProject(
  val appName: String,
  val packageId: String,
  val domainLabel: String,
  val zipFile: File,
  val filePaths: List<String>,
  val mainActivityPreview: String,
  val manifestPermissions: List<String>,
  val summaryMarkdown: String,
  val stack: AppBuildStack = AppBuildStack.WEB_IN_APP,
)

class OfflineAppProjectBuilder(private val context: Context) {

  private val buildsDir: File
    get() = File(context.filesDir, "ai_generated_builds").apply { mkdirs() }

  fun buildFullProjectZip(
    prompt: String,
    stack: AppBuildStack = AppBuildStack.WEB_IN_APP,
  ): GeneratedAppProject {
    val spec = deriveAppSpec(prompt)
    val files = LinkedHashMap<String, String>()
    var mainCode = ""
    when (stack) {
      AppBuildStack.WEB_IN_APP -> {
        AppStackGenerators.populateWebPwaProject(
          files = files,
          appName = spec.appName,
          promptSummary = spec.promptSummary,
          accentHex = spec.accentHex,
          templateKey = spec.template.name,
        )
        mainCode = files["index.html"].orEmpty()
      }
      AppBuildStack.FLUTTER -> {
        AppStackGenerators.populateFlutterProject(
          files = files,
          appName = spec.appName,
          slugName = spec.slugName,
          promptSummary = spec.promptSummary,
        )
        mainCode = files["lib/main.dart"].orEmpty()
      }
      AppBuildStack.REACT_NATIVE -> {
        AppStackGenerators.populateReactNativeProject(
          files = files,
          appName = spec.appName,
          slugName = spec.slugName,
          promptSummary = spec.promptSummary,
        )
        mainCode = files["App.js"].orEmpty()
      }
      AppBuildStack.GRADLE_COMPOSE -> {
        populateCoreGradleAndManifest(files, spec)
        mainCode = when (spec.template) {
          AppTemplate.BATTERY_MONITOR -> buildBatteryMonitorMainActivity(spec)
          AppTemplate.NETWORK_GUARD -> buildNetworkGuardMainActivity(spec)
          AppTemplate.NOTES_VAULT -> buildNotesVaultMainActivity(spec)
          AppTemplate.EXPENSE_TRACKER -> buildExpenseTrackerMainActivity(spec)
          AppTemplate.HABIT_TIMER -> buildHabitTimerMainActivity(spec)
          AppTemplate.CUSTOM_UTILITY -> buildCustomUtilityMainActivity(spec)
        }
        val pkgPath = spec.packageId.replace('.', '/')
        files["app/src/main/java/$pkgPath/MainActivity.kt"] = mainCode
      }
    }

    val zipFile = writeZipArchive(spec.slugName, files)
    val summary = formatBuildSummary(spec, files.keys.toList(), mainCode, zipFile, usedOnlineModel = false, stack = stack)

    return GeneratedAppProject(
      appName = spec.appName,
      packageId = spec.packageId,
      domainLabel = spec.domainLabel,
      zipFile = zipFile,
      filePaths = files.keys.toList(),
      mainActivityPreview = mainCode,
      manifestPermissions = if (stack == AppBuildStack.GRADLE_COMPOSE) spec.permissions else emptyList(),
      summaryMarkdown = summary,
      stack = stack,
    )
  }

  /**
   * Parses an Online AI response containing === FILE: path === or fenced code blocks,
   * merges with our verified stack template files so zero build scaffolding is missing,
   * and packages everything into a real buildable .zip.
   */
  fun packageOnlineResponseIntoZip(
    prompt: String,
    onlineText: String,
    stack: AppBuildStack = AppBuildStack.WEB_IN_APP,
  ): GeneratedAppProject {
    val spec = deriveAppSpec(prompt)
    val files = LinkedHashMap<String, String>()
    val pkgPath = spec.packageId.replace('.', '/')
    var customMain = ""

    when (stack) {
      AppBuildStack.WEB_IN_APP -> {
        AppStackGenerators.populateWebPwaProject(files, spec.appName, spec.promptSummary, spec.accentHex, spec.template.name)
        customMain = files["index.html"].orEmpty()
      }
      AppBuildStack.FLUTTER -> {
        AppStackGenerators.populateFlutterProject(files, spec.appName, spec.slugName, spec.promptSummary)
        customMain = files["lib/main.dart"].orEmpty()
      }
      AppBuildStack.REACT_NATIVE -> {
        AppStackGenerators.populateReactNativeProject(files, spec.appName, spec.slugName, spec.promptSummary)
        customMain = files["App.js"].orEmpty()
      }
      AppBuildStack.GRADLE_COMPOSE -> {
        populateCoreGradleAndManifest(files, spec)
        customMain = buildCustomUtilityMainActivity(spec)
      }
    }

    val parsedFiles = extractFilesFromModelText(onlineText)

    if (parsedFiles.isNotEmpty()) {
      parsedFiles.forEach { (rawPath, content) ->
        val safePath = rawPath.trim().trimStart('/').replace("..", "_")
        if (safePath.isNotBlank() && content.isNotBlank()) {
          files[safePath] = content
          if (safePath.endsWith("MainActivity.kt") || safePath.endsWith("index.html") || safePath.endsWith("main.dart") || safePath.endsWith("App.js")) {
            customMain = content
          }
        }
      }
      if (stack == AppBuildStack.GRADLE_COMPOSE && files.keys.none { it.endsWith("MainActivity.kt") }) {
        files["app/src/main/java/$pkgPath/MainActivity.kt"] = customMain
      }
    } else if (stack == AppBuildStack.GRADLE_COMPOSE) {
      val kotlinBlock = Regex("""```(?:kotlin)?\s*\n([\s\S]*?)```""").find(onlineText)?.groupValues?.getOrNull(1)?.trim()
      if (!kotlinBlock.isNullOrBlank() && "ComponentActivity" in kotlinBlock) {
        customMain = kotlinBlock
      }
      files["app/src/main/java/$pkgPath/MainActivity.kt"] = customMain
    } else if (stack == AppBuildStack.WEB_IN_APP) {
      val htmlBlock = Regex("""```(?:html)?\s*\n([\s\S]*?)```""").find(onlineText)?.groupValues?.getOrNull(1)?.trim()
      if (!htmlBlock.isNullOrBlank() && ("<html" in htmlBlock.lowercase() || "<body" in htmlBlock.lowercase() || "<div" in htmlBlock.lowercase())) {
        files["index.html"] = htmlBlock
        files["preview_bundle.html"] = htmlBlock
        customMain = htmlBlock
      }
    }

    if (stack == AppBuildStack.WEB_IN_APP && files.containsKey("index.html")) {
      val idx = files["index.html"].orEmpty()
      val css = files["styles.css"]
      val js = files["app.js"]
      if (!css.isNullOrBlank() || !js.isNullOrBlank()) {
        var bundled = idx
        if (!css.isNullOrBlank() && "styles.css" in bundled) {
          bundled = bundled.replace(Regex("""<link[^>]+styles\.css[^>]*>"""), "<style>\n$css\n</style>")
        }
        if (!js.isNullOrBlank() && "app.js" in bundled) {
          bundled = bundled.replace(Regex("""<script[^>]+app\.js[^>]*></script>"""), "<script>\n$js\n</script>")
        }
        files["preview_bundle.html"] = bundled
      } else {
        files["preview_bundle.html"] = idx
      }
    }

    val zipFile = writeZipArchive(spec.slugName, files)
    val summary = formatBuildSummary(spec, files.keys.toList(), customMain, zipFile, usedOnlineModel = true, stack = stack)

    return GeneratedAppProject(
      appName = spec.appName,
      packageId = spec.packageId,
      domainLabel = spec.domainLabel,
      zipFile = zipFile,
      filePaths = files.keys.toList(),
      mainActivityPreview = customMain,
      manifestPermissions = if (stack == AppBuildStack.GRADLE_COMPOSE) spec.permissions else emptyList(),
      summaryMarkdown = summary,
      stack = stack,
    )
  }

  private fun extractFilesFromModelText(text: String): Map<String, String> {
    val result = LinkedHashMap<String, String>()
    val markerRegex = Regex("""===\s*FILE:\s*([^\n=]+?)\s*===\s*\n""")
    val matches = markerRegex.findAll(text).toList()
    for (i in matches.indices) {
      val path = matches[i].groupValues[1].trim()
      val start = matches[i].range.last + 1
      val end = if (i + 1 < matches.size) matches[i + 1].range.first else text.length
      var body = text.substring(start, end).trim()
      // Strip optional markdown code fences around file body
      body = body.replace(Regex("""^```[a-zA-Z0-9_-]*\s*\n"""), "")
        .replace(Regex("""\n```\s*$"""), "")
        .trim()
      if (path.isNotBlank() && body.isNotBlank()) {
        result[path] = body
      }
    }
    return result
  }

  private enum class AppTemplate {
    BATTERY_MONITOR,
    NETWORK_GUARD,
    NOTES_VAULT,
    EXPENSE_TRACKER,
    HABIT_TIMER,
    CUSTOM_UTILITY,
  }

  private data class AppSpec(
    val appName: String,
    val slugName: String,
    val packageId: String,
    val domainLabel: String,
    val template: AppTemplate,
    val permissions: List<String>,
    val accentHex: String,
    val promptSummary: String,
  )

  private fun deriveAppSpec(prompt: String): AppSpec {
    val cleanPrompt = prompt
      .replace(Regex("(?i)^(build|create|make|generate)\\s+(an?|the)?\\s*"), "")
      .replace(Regex("(?i)\\b(android|material 3|compose|app|application)\\b"), " ")
      .replace(Regex("[^a-zA-Z0-9 ]"), " ")
      .trim()
    val words = cleanPrompt.split(Regex("\\s+")).filter { it.length >= 2 }.take(3)
    val baseName = if (words.isNotEmpty()) {
      words.joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
    } else {
      "Guard Utility"
    }.take(24)

    val slug = words.joinToString("") { it.lowercase(Locale.US) }.ifBlank { "guardutility" }.take(20)
    val pkg = "com.deviceguard.generated.$slug"
    val lower = prompt.lowercase(Locale.US)

    val (template, domainLabel, perms, accentHex) = when {
      Regex("""\b(battery|power|thermal|charge|watt|volt|cpu|ram|system)\b""").containsMatchIn(lower) ->
        Quad(AppTemplate.BATTERY_MONITOR, "Battery & Thermal Monitor", emptyList(), "0xFF00E59B")
      Regex("""\b(wifi|wi-fi|network|dns|ping|firewall|port|packet|ip|guard)\b""").containsMatchIn(lower) ->
        Quad(
          AppTemplate.NETWORK_GUARD,
          "Network & Wi-Fi Inspector",
          listOf("android.permission.ACCESS_NETWORK_STATE", "android.permission.INTERNET"),
          "0xFF38BDF8",
        )
      Regex("""\b(note|vault|journal|diary|todo|task|checklist|memo|secret)\b""").containsMatchIn(lower) ->
        Quad(AppTemplate.NOTES_VAULT, "Local Notes & Task Vault", emptyList(), "0xFFA78BFA")
      Regex("""\b(expense|budget|money|spend|finance|wallet|cost|bill)\b""").containsMatchIn(lower) ->
        Quad(AppTemplate.EXPENSE_TRACKER, "Offline Budget & Expense Log", emptyList(), "0xFF34D399")
      Regex("""\b(habit|workout|fitness|timer|pomodoro|focus|streak|clock)\b""").containsMatchIn(lower) ->
        Quad(AppTemplate.HABIT_TIMER, "Focus Timer & Habit Tracker", emptyList(), "0xFFF59E0B")
      else ->
        Quad(AppTemplate.CUSTOM_UTILITY, "Custom Compose Workspace", emptyList(), "0xFF00E59B")
    }

    return AppSpec(
      appName = baseName,
      slugName = baseName.replace(" ", "_"),
      packageId = pkg,
      domainLabel = domainLabel,
      template = template,
      permissions = perms,
      accentHex = accentHex,
      promptSummary = prompt.trim().take(120),
    )
  }

  private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

  private fun populateCoreGradleAndManifest(files: MutableMap<String, String>, spec: AppSpec) {
    val pkgPath = spec.packageId.replace('.', '/')

    files["settings.gradle.kts"] = """
      pluginManagement {
        repositories {
          google()
          mavenCentral()
          gradlePluginPortal()
        }
      }
      dependencyResolutionManagement {
        repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
        repositories {
          google()
          mavenCentral()
        }
      }
      rootProject.name = "${spec.appName}"
      include(":app")
    """.trimIndent() + "\n"

    files["gradle/libs.versions.toml"] = """
      [versions]
      agp = "8.7.3"
      kotlin = "2.0.21"
      coreKtx = "1.15.0"
      activityCompose = "1.9.3"
      composeBom = "2024.12.01"

      [libraries]
      androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
      androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
      androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
      androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
      androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
      androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
      androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
      androidx-compose-material-icons-extended = { group = "androidx.compose.material.icons", name = "material-icons-extended" }

      [plugins]
      android-application = { id = "com.android.application", version.ref = "agp" }
      kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
      kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
    """.trimIndent() + "\n"

    files["gradle/wrapper/gradle-wrapper.properties"] = """
      distributionBase=GRADLE_USER_HOME
      distributionPath=wrapper/dists
      distributionUrl=https\://services.gradle.org/distributions/gradle-8.9-bin.zip
      networkTimeout=10000
      validateDistributionUrl=true
      zipStoreBase=GRADLE_USER_HOME
      zipStorePath=wrapper/dists
    """.trimIndent() + "\n"

    files["gradle.properties"] = """
      org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
      android.useAndroidX=true
      android.nonTransitiveRClass=true
      kotlin.code.style=official
    """.trimIndent() + "\n"

    files["build.gradle.kts"] = """
      plugins {
        alias(libs.plugins.android.application) apply false
        alias(libs.plugins.kotlin.android) apply false
        alias(libs.plugins.kotlin.compose) apply false
      }
    """.trimIndent() + "\n"

    files["app/build.gradle.kts"] = """
      plugins {
        alias(libs.plugins.android.application)
        alias(libs.plugins.kotlin.android)
        alias(libs.plugins.kotlin.compose)
      }

      android {
        namespace = "${spec.packageId}"
        compileSdk = 35

        defaultConfig {
          applicationId = "${spec.packageId}"
          minSdk = 24
          targetSdk = 35
          versionCode = 1
          versionName = "1.0"
        }

        buildTypes {
          release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
          }
        }
        compileOptions {
          sourceCompatibility = JavaVersion.VERSION_17
          targetCompatibility = JavaVersion.VERSION_17
        }
        kotlinOptions {
          jvmTarget = "17"
        }
        buildFeatures {
          compose = true
        }
      }

      dependencies {
        implementation(libs.androidx.core.ktx)
        implementation(libs.androidx.activity.compose)
        implementation(platform(libs.androidx.compose.bom))
        implementation(libs.androidx.compose.ui)
        implementation(libs.androidx.compose.ui.graphics)
        implementation(libs.androidx.compose.ui.tooling.preview)
        implementation(libs.androidx.compose.material3)
        implementation(libs.androidx.compose.material.icons.extended)
      }
    """.trimIndent() + "\n"

    files["app/proguard-rules.pro"] = "# Generated by DeviceGuard - APK Builder App Builder\n"

    val permXml = if (spec.permissions.isEmpty()) {
      "    <!-- Zero dangerous permissions required -->"
    } else {
      spec.permissions.joinToString("\n") { "    <uses-permission android:name=\"$it\" />" }
    }

    files["app/src/main/AndroidManifest.xml"] = """
      <?xml version="1.0" encoding="utf-8"?>
      <manifest xmlns:android="http://schemas.android.com/apk/res/android">
      $permXml

          <application
              android:allowBackup="false"
              android:label="@string/app_name"
              android:supportsRtl="true"
              android:theme="@style/Theme.GeneratedApp">
              <activity
                  android:name=".MainActivity"
                  android:exported="true">
                  <intent-filter>
                      <action android:name="android.intent.action.MAIN" />
                      <category android:name="android.intent.category.LAUNCHER" />
                  </intent-filter>
              </activity>
          </application>
      </manifest>
    """.trimIndent() + "\n"

    files["app/src/main/res/values/strings.xml"] = """
      <resources>
          <string name="app_name">${spec.appName}</string>
      </resources>
    """.trimIndent() + "\n"

    files["app/src/main/res/values/themes.xml"] = """
      <resources>
          <style name="Theme.GeneratedApp" parent="android:Theme.Material.Light.NoActionBar" />
      </resources>
    """.trimIndent() + "\n"

    files["app/src/main/java/$pkgPath/ui/theme/Theme.kt"] = """
      package ${spec.packageId}.ui.theme

      import androidx.compose.material3.MaterialTheme
      import androidx.compose.material3.darkColorScheme
      import androidx.compose.runtime.Composable
      import androidx.compose.ui.graphics.Color

      private val AppColorScheme = darkColorScheme(
        primary = Color(${spec.accentHex}),
        onPrimary = Color(0xFF061214),
        secondary = Color(0xFF38BDF8),
        background = Color(0xFF0A0F14),
        surface = Color(0xFF121922),
        surfaceContainer = Color(0xFF17202B),
        onBackground = Color(0xFFF1F5F9),
        onSurface = Color(0xFFF1F5F9),
        onSurfaceVariant = Color(0xFF94A3B8),
      )

      @Composable
      fun GeneratedAppTheme(content: @Composable () -> Unit) {
        MaterialTheme(colorScheme = AppColorScheme, content = content)
      }
    """.trimIndent() + "\n"

    files[".github/workflows/build-apk.yml"] = """
      name: Build Debug APK

      on:
        push:
          branches: [ main, master ]
        workflow_dispatch:

      jobs:
        build:
          runs-on: ubuntu-latest
          steps:
            - uses: actions/checkout@v4
            - uses: actions/setup-java@v4
              with:
                distribution: temurin
                java-version: "17"
            - uses: android-actions/setup-android@v3
            - uses: gradle/actions/setup-gradle@v4
              with:
                gradle-version: "8.9"
            - name: Build Debug APK
              run: gradle :app:assembleDebug --no-daemon --stacktrace
            - name: Upload APK
              uses: actions/upload-artifact@v4
              with:
                name: ${spec.slugName}-debug-apk
                path: app/build/outputs/apk/debug/*.apk
    """.trimIndent() + "\n"

    files["README.md"] = """
      # ${spec.appName}

      Generated by **DeviceGuard - APK Builder** (${spec.domainLabel}).

      ## Package Details
      - **Application ID:** `${spec.packageId}`
      - **Min SDK:** 24 (Android 7.0) | **Target SDK:** 35
      - **Stack:** Kotlin + Jetpack Compose + Material 3 (100% offline-first)

      ## Build APK for Free with GitHub Actions
      1. Extract this `.zip` into a new GitHub repository (make sure `.github/workflows/build-apk.yml` is pushed!).
      2. Open the **Actions** tab in your GitHub repository.
      3. Run **Build Debug APK** and download `${spec.slugName}-debug-apk`.

      ## Build Locally in Android Studio
      Open the extracted folder in Android Studio Ladybug+ and click **Run** or execute:
      ```bash
      ./gradlew :app:assembleDebug
      ```
    """.trimIndent() + "\n"
  }

  private fun buildBatteryMonitorMainActivity(spec: AppSpec): String = """
    package ${spec.packageId}

    import android.app.ActivityManager
    import android.content.Context
    import android.content.Intent
    import android.content.IntentFilter
    import android.os.BatteryManager
    import android.os.Build
    import android.os.Bundle
    import android.os.PowerManager
    import androidx.activity.ComponentActivity
    import androidx.activity.compose.setContent
    import androidx.activity.enableEdgeToEdge
    import androidx.compose.foundation.layout.*
    import androidx.compose.foundation.lazy.LazyColumn
    import androidx.compose.material.icons.Icons
    import androidx.compose.material.icons.filled.BatteryChargingFull
    import androidx.compose.material.icons.filled.Memory
    import androidx.compose.material.icons.filled.Refresh
    import androidx.compose.material.icons.filled.Thermostat
    import androidx.compose.material3.*
    import androidx.compose.runtime.*
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.text.font.FontWeight
    import androidx.compose.ui.unit.dp
    import ${spec.packageId}.ui.theme.GeneratedAppTheme
    import java.util.Locale

    class MainActivity : ComponentActivity() {
      override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
          GeneratedAppTheme {
            BatteryMonitorScreen(context = applicationContext)
          }
        }
      }
    }

    data class LivePowerSnapshot(
      val levelPct: Int,
      val tempC: Float,
      val voltageMv: Int,
      val statusLabel: String,
      val ramAvailMb: Long,
      val ramTotalMb: Long,
      val thermalLabel: String,
    )

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun BatteryMonitorScreen(context: Context) {
      var refreshTick by remember { mutableIntStateOf(0) }
      val snap = remember(refreshTick) { samplePower(context) }

      Scaffold(
        topBar = {
          TopAppBar(
            title = { Text("${spec.appName}") },
            actions = {
              IconButton(onClick = { refreshTick++ }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh telemetry")
              }
            },
          )
        },
      ) { padding ->
        LazyColumn(
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxSize().padding(padding),
        ) {
          item {
            Card(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Spacer(Modifier.width(8.dp))
                  Text("Battery Charge: ${'$'}{snap.levelPct}%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(progress = { (snap.levelPct / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Text("State: ${'$'}{snap.statusLabel} • Voltage: ${'$'}{snap.voltageMv} mV", style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
          item {
            Card(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Filled.Thermostat, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                  Spacer(Modifier.width(8.dp))
                  Text("Thermal: ${'$'}{String.format(Locale.US, "%.1f", snap.tempC)}°C (${'$'}{snap.thermalLabel})", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                  if (snap.tempC >= 40f) "Warm! Pause heavy gaming or unplug fast charging to protect battery cells."
                  else "Temperature is in the optimal 20–38°C safe band.",
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          }
          item {
            Card(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Filled.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Spacer(Modifier.width(8.dp))
                  Text("System RAM: ${'$'}{snap.ramAvailMb} MB free / ${'$'}{snap.ramTotalMb} MB", style = MaterialTheme.typography.titleMedium)
                }
                Button(onClick = { refreshTick++ }, modifier = Modifier.fillMaxWidth()) {
                  Text("Sample Live Sensors Now")
                }
              }
            }
          }
        }
      }
    }

    private fun samplePower(context: Context): LivePowerSnapshot {
      val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
      val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: 0
      val scale = (intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
      val temp = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
      val volt = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
      val status = when (intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        else -> "Discharging"
      }
      val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
      val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
      val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        if (pm.currentThermalStatus == PowerManager.THERMAL_STATUS_NONE) "Nominal" else "Warm / Active"
      } else "Nominal"
      return LivePowerSnapshot((level * 100) / scale, temp, volt, status, mi.availMem / 1048576L, mi.totalMem / 1048576L, thermal)
    }
  """.trimIndent() + "\n"

  private fun buildNetworkGuardMainActivity(spec: AppSpec): String = """
    package ${spec.packageId}

    import android.content.Context
    import android.net.ConnectivityManager
    import android.net.NetworkCapabilities
    import android.os.Bundle
    import androidx.activity.ComponentActivity
    import androidx.activity.compose.setContent
    import androidx.activity.enableEdgeToEdge
    import androidx.compose.foundation.layout.*
    import androidx.compose.foundation.lazy.LazyColumn
    import androidx.compose.material.icons.Icons
    import androidx.compose.material.icons.filled.NetworkCheck
    import androidx.compose.material.icons.filled.Refresh
    import androidx.compose.material.icons.filled.Security
    import androidx.compose.material3.*
    import androidx.compose.runtime.*
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.text.font.FontWeight
    import androidx.compose.ui.unit.dp
    import ${spec.packageId}.ui.theme.GeneratedAppTheme
    import java.net.InetSocketAddress
    import java.net.Socket
    import kotlinx.coroutines.Dispatchers
    import kotlinx.coroutines.launch
    import kotlinx.coroutines.withContext

    class MainActivity : ComponentActivity() {
      override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
          GeneratedAppTheme {
            NetworkGuardScreen(applicationContext)
          }
        }
      }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun NetworkGuardScreen(context: Context) {
      var refreshTick by remember { mutableIntStateOf(0) }
      var pingResult by remember { mutableStateOf("Tap Ping DNS to test latency") }
      val scope = rememberCoroutineScope()
      val netInfo = remember(refreshTick) { inspectNetwork(context) }

      Scaffold(
        topBar = {
          TopAppBar(
            title = { Text("${spec.appName}") },
            actions = {
              IconButton(onClick = { refreshTick++ }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh network status")
              }
            },
          )
        },
      ) { padding ->
        LazyColumn(
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxSize().padding(padding),
        ) {
          item {
            Card(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Filled.NetworkCheck, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Spacer(Modifier.width(8.dp))
                  Text("Active Transport", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(netInfo, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
          item {
            Card(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                  Spacer(Modifier.width(8.dp))
                  Text("Connectivity Probe (1.1.1.1:443)", style = MaterialTheme.typography.titleMedium)
                }
                Text(pingResult, style = MaterialTheme.typography.bodySmall)
                Button(
                  onClick = {
                    scope.launch {
                      pingResult = "Testing TLS reachability…"
                      pingResult = withContext(Dispatchers.IO) {
                        runCatching {
                          val t0 = System.currentTimeMillis()
                          Socket().use { s -> s.connect(InetSocketAddress("1.1.1.1", 443), 2500) }
                          "Connected in ${'$'}{System.currentTimeMillis() - t0} ms"
                        }.getOrElse { "Offline or blocked (${'$'}{it.javaClass.simpleName})" }
                      }
                    }
                  },
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text("Run Latency Check")
                }
              }
            }
          }
        }
      }
    }

    private fun inspectNetwork(context: Context): String {
      val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
      val net = cm.activeNetwork ?: return "Disconnected / Offline"
      val caps = cm.getNetworkCapabilities(net) ?: return "No network capabilities"
      val transports = buildList {
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("Wi-Fi")
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("Cellular")
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("VPN Tunnel Active")
      }
      val lp = cm.getLinkProperties(net)
      val dns = lp?.dnsServers?.joinToString { it.hostAddress ?: "" } ?: "None"
      return "Interfaces: ${'$'}{transports.joinToString(", ")}\nDNS Servers: ${'$'}dns"
    }
  """.trimIndent() + "\n"

  private fun buildNotesVaultMainActivity(spec: AppSpec): String = """
    package ${spec.packageId}

    import android.content.Context
    import android.os.Bundle
    import androidx.activity.ComponentActivity
    import androidx.activity.compose.setContent
    import androidx.activity.enableEdgeToEdge
    import androidx.compose.foundation.layout.*
    import androidx.compose.foundation.lazy.LazyColumn
    import androidx.compose.foundation.lazy.items
    import androidx.compose.material.icons.Icons
    import androidx.compose.material.icons.filled.Add
    import androidx.compose.material.icons.filled.Delete
    import androidx.compose.material.icons.filled.Lock
    import androidx.compose.material3.*
    import androidx.compose.runtime.*
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.text.font.FontWeight
    import androidx.compose.ui.unit.dp
    import ${spec.packageId}.ui.theme.GeneratedAppTheme
    import org.json.JSONArray
    import org.json.JSONObject

    class MainActivity : ComponentActivity() {
      override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
          GeneratedAppTheme {
            VaultNotesScreen(applicationContext)
          }
        }
      }
    }

    data class NoteItem(val id: Long, val title: String, val body: String)

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun VaultNotesScreen(context: Context) {
      val prefs = remember { context.getSharedPreferences("local_vault_notes", Context.MODE_PRIVATE) }
      var notes by remember { mutableStateOf(loadNotes(prefs.getString("notes_json", null))) }
      var search by remember { mutableStateOf("") }
      var titleInput by remember { mutableStateOf("") }
      var bodyInput by remember { mutableStateOf("") }

      fun persist(next: List<NoteItem>) {
        notes = next
        val arr = JSONArray()
        next.forEach { n ->
          arr.put(JSONObject().put("id", n.id).put("title", n.title).put("body", n.body))
        }
        prefs.edit().putString("notes_json", arr.toString()).apply()
      }

      val filtered = remember(notes, search) {
        if (search.isBlank()) notes else notes.filter {
          it.title.contains(search, ignoreCase = true) || it.body.contains(search, ignoreCase = true)
        }
      }

      Scaffold(
        topBar = {
          TopAppBar(
            title = { Text("${spec.appName}") },
            actions = { Icon(Icons.Filled.Lock, contentDescription = "Local only", modifier = Modifier.padding(end = 12.dp)) },
          )
        },
      ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Search local vault") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(value = titleInput, onValueChange = { titleInput = it }, label = { Text("Note title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = bodyInput, onValueChange = { bodyInput = it }, label = { Text("Content") }, modifier = Modifier.fillMaxWidth())
              Button(
                onClick = {
                  if (titleInput.isNotBlank() || bodyInput.isNotBlank()) {
                    persist(listOf(NoteItem(System.currentTimeMillis(), titleInput.ifBlank { "Untitled" }, bodyInput)) + notes)
                    titleInput = ""
                    bodyInput = ""
                  }
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Save Note Locally")
              }
            }
          }
          LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(filtered, key = { it.id }) { item ->
              Card(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(item.body, style = MaterialTheme.typography.bodySmall)
                  }
                  IconButton(onClick = { persist(notes.filterNot { it.id == item.id }) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete note")
                  }
                }
              }
            }
          }
        }
      }
    }

    private fun loadNotes(raw: String?): List<NoteItem> {
      if (raw.isNullOrBlank()) return emptyList()
      return runCatching {
        val arr = JSONArray(raw)
        buildList {
          for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(NoteItem(o.getLong("id"), o.getString("title"), o.getString("body")))
          }
        }
      }.getOrDefault(emptyList())
    }
  """.trimIndent() + "\n"

  private fun buildExpenseTrackerMainActivity(spec: AppSpec): String = """
    package ${spec.packageId}

    import android.os.Bundle
    import androidx.activity.ComponentActivity
    import androidx.activity.compose.setContent
    import androidx.activity.enableEdgeToEdge
    import androidx.compose.foundation.layout.*
    import androidx.compose.foundation.lazy.LazyColumn
    import androidx.compose.foundation.lazy.items
    import androidx.compose.material.icons.Icons
    import androidx.compose.material.icons.filled.Add
    import androidx.compose.material.icons.filled.Delete
    import androidx.compose.material3.*
    import androidx.compose.runtime.*
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.text.font.FontWeight
    import androidx.compose.ui.unit.dp
    import ${spec.packageId}.ui.theme.GeneratedAppTheme
    import java.util.Locale

    class MainActivity : ComponentActivity() {
      override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
          GeneratedAppTheme { ExpenseTrackerScreen() }
        }
      }
    }

    data class ExpenseEntry(val id: Long, val label: String, val amount: Double, val category: String)

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun ExpenseTrackerScreen() {
      var entries by remember { mutableStateOf(listOf<ExpenseEntry>()) }
      var label by remember { mutableStateOf("") }
      var amountText by remember { mutableStateOf("") }
      var category by remember { mutableStateOf("General") }
      val total = entries.sumOf { it.amount }

      Scaffold(topBar = { TopAppBar(title = { Text("${spec.appName}") }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
              Text("Total Tracked", style = MaterialTheme.typography.labelMedium)
              Text(String.format(Locale.US, "${'$'}%.2f", total), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Item") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Amount") }, modifier = Modifier.width(120.dp), singleLine = true)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("General", "Food", "Tech", "Bills").forEach { cat ->
              FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
            }
          }
          Button(
            onClick = {
              val amt = amountText.toDoubleOrNull() ?: return@Button
              if (amt > 0 && label.isNotBlank()) {
                entries = listOf(ExpenseEntry(System.currentTimeMillis(), label.trim(), amt, category)) + entries
                label = ""
                amountText = ""
              }
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Add Expense")
          }
          LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(entries, key = { it.id }) { e ->
              Card(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(e.label, fontWeight = FontWeight.Bold)
                    Text(e.category, style = MaterialTheme.typography.labelSmall)
                  }
                  Text(String.format(Locale.US, "${'$'}%.2f", e.amount), fontWeight = FontWeight.Bold)
                  IconButton(onClick = { entries = entries.filterNot { it.id == e.id } }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove")
                  }
                }
              }
            }
          }
        }
      }
    }
  """.trimIndent() + "\n"

  private fun buildHabitTimerMainActivity(spec: AppSpec): String = """
    package ${spec.packageId}

    import android.os.Bundle
    import androidx.activity.ComponentActivity
    import androidx.activity.compose.setContent
    import androidx.activity.enableEdgeToEdge
    import androidx.compose.foundation.layout.*
    import androidx.compose.material3.*
    import androidx.compose.runtime.*
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.text.font.FontWeight
    import androidx.compose.ui.unit.dp
    import ${spec.packageId}.ui.theme.GeneratedAppTheme
    import java.util.Locale
    import kotlinx.coroutines.delay

    class MainActivity : ComponentActivity() {
      override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
          GeneratedAppTheme { FocusTimerScreen() }
        }
      }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun FocusTimerScreen() {
      var remainingSec by remember { mutableIntStateOf(25 * 60) }
      var running by remember { mutableStateOf(false) }
      var completedSessions by remember { mutableIntStateOf(0) }

      LaunchedEffect(running) {
        while (running && remainingSec > 0) {
          delay(1000L)
          remainingSec--
          if (remainingSec == 0) {
            running = false
            completedSessions++
          }
        }
      }

      Scaffold(topBar = { TopAppBar(title = { Text("${spec.appName}") }) }) { padding ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp),
          modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
        ) {
          Card(modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(24.dp)) {
              val mins = remainingSec / 60
              val secs = remainingSec % 60
              Text(String.format(Locale.US, "%02d:%02d", mins, secs), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
              Text("Completed sessions: ${'$'}completedSessions", style = MaterialTheme.typography.bodyMedium)
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { running = !running }, modifier = Modifier.weight(1f)) {
              Text(if (running) "Pause" else "Start")
            }
            OutlinedButton(onClick = { running = false; remainingSec = 25 * 60 }, modifier = Modifier.weight(1f)) {
              Text("Reset 25m")
            }
          }
        }
      }
    }
  """.trimIndent() + "\n"

  private fun buildCustomUtilityMainActivity(spec: AppSpec): String = """
    package ${spec.packageId}

    import android.os.Bundle
    import androidx.activity.ComponentActivity
    import androidx.activity.compose.setContent
    import androidx.activity.enableEdgeToEdge
    import androidx.compose.foundation.layout.*
    import androidx.compose.foundation.lazy.LazyColumn
    import androidx.compose.foundation.lazy.items
    import androidx.compose.material.icons.Icons
    import androidx.compose.material.icons.filled.Add
    import androidx.compose.material.icons.filled.CheckCircle
    import androidx.compose.material.icons.filled.Delete
    import androidx.compose.material3.*
    import androidx.compose.runtime.*
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.text.font.FontWeight
    import androidx.compose.ui.unit.dp
    import ${spec.packageId}.ui.theme.GeneratedAppTheme

    class MainActivity : ComponentActivity() {
      override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
          GeneratedAppTheme { CustomWorkspaceScreen() }
        }
      }
    }

    data class WorkspaceEntry(val id: Long, val text: String, val done: Boolean = false)

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun CustomWorkspaceScreen() {
      var entries by remember { mutableStateOf(listOf(WorkspaceEntry(1L, "Initial module ready", true))) }
      var input by remember { mutableStateOf("") }

      Scaffold(topBar = { TopAppBar(title = { Text("${spec.appName}") }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("${spec.appName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text("Offline Material 3 Jetpack Compose project built for: ${spec.promptSummary.replace("\"", "'")}", style = MaterialTheme.typography.bodySmall)
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Add item") }, modifier = Modifier.weight(1f), singleLine = true)
            Button(onClick = {
              if (input.isNotBlank()) {
                entries = listOf(WorkspaceEntry(System.currentTimeMillis(), input.trim())) + entries
                input = ""
              }
            }) {
              Icon(Icons.Filled.Add, contentDescription = "Add")
            }
          }
          LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(entries, key = { it.id }) { item ->
              Card(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                  IconButton(onClick = {
                    entries = entries.map { if (it.id == item.id) it.copy(done = !it.done) else it }
                  }) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = "Toggle", tint = if (item.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Text(item.text, modifier = Modifier.weight(1f))
                  IconButton(onClick = { entries = entries.filterNot { it.id == item.id } }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete")
                  }
                }
              }
            }
          }
        }
      }
    }
  """.trimIndent() + "\n"

  private fun writeZipArchive(slugName: String, files: Map<String, String>): File {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val outFile = File(buildsDir, "${slugName}_AndroidProject_$stamp.zip")
    ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
      files.forEach { (path, content) ->
        zos.putNextEntry(ZipEntry(path))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }
    }
    return outFile
  }

  private fun formatBuildSummary(
    spec: AppSpec,
    filePaths: List<String>,
    mainCode: String,
    zipFile: File,
    usedOnlineModel: Boolean,
    stack: AppBuildStack = AppBuildStack.WEB_IN_APP,
  ): String = buildString {
    val kb = (zipFile.length() / 1024.0).coerceAtLeast(1.0)
    appendLine("${stack.label.uppercase(Locale.US)} PROJECT GENERATED!")
    appendLine("• Stack: ${stack.label} (${stack.badge})")
    appendLine("• Engine: ${if (usedOnlineModel) "Online AI Boost + Local Packager" else "Offline App Architect Engine"}")
    appendLine("• App Name: ${spec.appName} (${spec.domainLabel})")
    if (stack == AppBuildStack.GRADLE_COMPOSE) {
      appendLine("• Package ID: ${spec.packageId}")
    }
    appendLine("• Archive: ${zipFile.name} (${String.format(Locale.US, "%.1f KB", kb)}, ${filePaths.size} files)")
    appendLine()
    appendLine("FILES INCLUDED IN PROJECT ZIP:")
    filePaths.forEach { appendLine("  ✓ $it") }
    appendLine()
    when (stack) {
      AppBuildStack.WEB_IN_APP -> {
        appendLine("HOW TO RUN:")
        appendLine("1. Tap 'Run In-App' below to launch your app right inside DeviceGuard (zero Gradle or internet needed).")
        appendLine("2. Tap 'Save .zip' to export, host anywhere, or wrap with Capacitor on PC for a Play-ready APK.")
      }
      AppBuildStack.GRADLE_COMPOSE -> {
        appendLine("HOW TO COMPILE INTO AN APK:")
        appendLine("1. Tap 'Save .zip' or 'Audit in ZIP → APK Kit'.")
        appendLine("2. Compile in the cloud via APK Lab → GitHub Actions (workflow + gradle.properties included).")
      }
      AppBuildStack.FLUTTER -> {
        appendLine("HOW TO COMPILE INTO AN APK:")
        appendLine("1. Tap 'Save .zip' or 'Audit in ZIP → APK Kit'.")
        appendLine("2. Compile via GitHub Actions (Flutter workflow included) or run 'flutter build apk --debug' on PC.")
      }
      AppBuildStack.REACT_NATIVE -> {
        appendLine("HOW TO RUN / BUILD:")
        appendLine("1. Extract and run 'npm install && npx expo start' on PC, or use EAS Build / expo prebuild for Android APK.")
      }
    }
    appendLine()
    val previewTitle = when (stack) {
      AppBuildStack.WEB_IN_APP -> "INDEX.HTML PREVIEW (First 16 lines):"
      AppBuildStack.FLUTTER -> "LIB/MAIN.DART PREVIEW (First 16 lines):"
      AppBuildStack.REACT_NATIVE -> "APP.JS PREVIEW (First 16 lines):"
      AppBuildStack.GRADLE_COMPOSE -> "MAINACTIVITY.KT PREVIEW (First 16 lines):"
    }
    appendLine(previewTitle)
    mainCode.lines().take(16).forEach { appendLine("  $it") }
  }.trim()
}
