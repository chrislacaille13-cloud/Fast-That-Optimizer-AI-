package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.AppBuildStack
import com.example.core.ai.OfflineAppProjectBuilder
import com.example.data.PerformanceMode
import com.example.data.UserSettings
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app name matches DeviceGuard - APK Builder and flagship nav labels exist`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("DeviceGuard - APK Builder", appName)
    assertEquals("ZIP→APK", context.getString(R.string.nav_lab))
    assertEquals("Builder", context.getString(R.string.nav_ai))
  }

  @Test
  fun `default preferences keep online AI disabled and expose 4 performance modes`() {
    val defaults = UserSettings()
    assertFalse("Online AI must stay OFF by default", defaults.onlineAiEnabled)
    assertEquals(PerformanceMode.STANDARD, defaults.performanceMode)
    assertEquals(4, PerformanceMode.entries.size)
  }

  @Test
  fun `offline app builder writes complete Gradle and GitHub APK project zip`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val builder = OfflineAppProjectBuilder(context)
    val generated = builder.buildFullProjectZip("Build a Battery Health Monitor with alerts", AppBuildStack.GRADLE_COMPOSE)

    assertTrue("Generated ZIP file should exist", generated.zipFile.exists())
    assertTrue("Generated ZIP should be non-empty", generated.zipFile.length() > 1024)

    ZipFile(generated.zipFile).use { zip ->
      val entries = zip.entries().asSequence().map { it.name }.toSet()
      assertTrue(entries.contains("app/build.gradle.kts"))
      assertTrue(entries.contains("gradle.properties"))
      assertTrue(entries.contains("app/src/main/AndroidManifest.xml"))
      assertTrue(entries.contains("gradle/libs.versions.toml"))
      assertTrue(entries.contains(".github/workflows/build-apk.yml"))
      assertTrue(entries.any { it.endsWith("MainActivity.kt") })
      assertTrue(entries.any { it.endsWith("Theme.kt") })
    }
  }

  @Test
  fun `online response packager merges model files into guaranteed Gradle scaffold`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val builder = OfflineAppProjectBuilder(context)
    val fakeModelOutput = """
      === FILE: app/src/main/java/com/custom/app/MainActivity.kt ===
      ```kotlin
      package com.custom.app
      import androidx.activity.ComponentActivity
      class MainActivity : ComponentActivity()
      ```
    """.trimIndent()

    val packaged = builder.packageOnlineResponseIntoZip("Build a custom tracker", fakeModelOutput, AppBuildStack.GRADLE_COMPOSE)
    ZipFile(packaged.zipFile).use { zip ->
      val entries = zip.entries().asSequence().map { it.name }.toSet()
      assertTrue(entries.contains("app/src/main/java/com/custom/app/MainActivity.kt"))
      assertTrue(entries.contains(".github/workflows/build-apk.yml"))
      assertTrue(entries.contains("app/build.gradle.kts"))
    }
  }

  @Test
  fun `default offline app builder produces in-app compatible web pwa zip`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val builder = OfflineAppProjectBuilder(context)
    val generated = builder.buildFullProjectZip("Build a quick notes app")

    assertEquals(AppBuildStack.WEB_IN_APP, generated.stack)
    assertTrue(generated.zipFile.exists())
    ZipFile(generated.zipFile).use { zip ->
      val entries = zip.entries().asSequence().map { it.name }.toSet()
      assertTrue(entries.contains("index.html"))
      assertTrue(entries.contains("styles.css"))
      assertTrue(entries.contains("app.js"))
      assertTrue(entries.contains("manifest.json"))
      assertTrue(entries.contains("preview_bundle.html"))
    }
  }
}
