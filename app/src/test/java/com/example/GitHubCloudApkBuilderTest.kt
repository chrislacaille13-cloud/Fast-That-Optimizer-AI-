package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.core.builder.GitHubCloudApkBuilder
import com.example.core.builder.ZipProjectAnalyzer
import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubCloudApkBuilderTest {

  private fun createSampleZip(context: Context, entries: Map<String, ByteArray>): File {
    val f = File(context.cacheDir, "test_proj_${System.nanoTime()}.zip")
    ZipOutputStream(FileOutputStream(f)).use { zos ->
      entries.forEach { (name, bytes) ->
        zos.putNextEntry(ZipEntry(name))
        zos.write(bytes)
        zos.closeEntry()
      }
    }
    return f
  }

  private fun createArtifactZipBytes(apkName: String, apkContent: ByteArray): ByteArray {
    val bos = ByteArrayOutputStream()
    ZipOutputStream(bos).use { zos ->
      zos.putNextEntry(ZipEntry(apkName))
      zos.write(apkContent)
      zos.closeEntry()
    }
    return bos.toByteArray()
  }

  @Test
  fun `extracts bundled prebuilt apk offline from zip`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val fakeApk = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 1, 2, 3, 4)
    val zipFile = createSampleZip(
      context,
      mapOf("dist/sample-debug.apk" to fakeApk),
    )

    val builder = GitHubCloudApkBuilder(context)
    val result = builder.extractPrebuiltApkFromZip(Uri.fromFile(zipFile)).getOrThrow()

    assertTrue(result.apkFile.exists())
    assertEquals("sample-debug.apk", result.fileName)
    assertEquals(fakeApk.size.toLong(), result.sizeBytes)
  }

  @Test
  fun `github actions zip-to-apk compiler pushes tree, polls run, follows redirect, and extracts apk`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val projZip = createSampleZip(
      context,
      mapOf(
        "MyApp-main/settings.gradle.kts" to "rootProject.name = \"MyApp\"".toByteArray(),
        "MyApp-main/app/build.gradle.kts" to "android { defaultConfig { applicationId = \"com.test.myapp\" } }".toByteArray(),
        "MyApp-main/app/src/main/AndroidManifest.xml" to "<manifest/>".toByteArray(),
      ),
    )
    val analyzer = ZipProjectAnalyzer(context)
    val analysis = analyzer.analyzeZip(Uri.fromFile(projZip))
    assertTrue(analysis.termuxBuildScript.contains("assembleDebug"))

    val builtApkBytes = "PK\u0003\u0004MOCK_COMPILED_APK_BINARY".toByteArray()
    val artifactZipBytes = createArtifactZipBytes("app-debug.apk", builtApkBytes)

    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/") { ex ->
      val path = ex.requestURI.path
      when {
        ex.requestMethod == "GET" && path == "/user" -> {
          val resp = JSONObject().put("login", "octocat").toString().toByteArray()
          ex.sendResponseHeaders(200, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        ex.requestMethod == "GET" && path == "/repos/octocat/deviceguard-apk-builder" -> {
          val resp = JSONObject().put("default_branch", "main").toString().toByteArray()
          ex.sendResponseHeaders(200, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        ex.requestMethod == "GET" && path == "/repos/octocat/deviceguard-apk-builder/git/ref/heads/main" -> {
          val resp = JSONObject().put("object", JSONObject().put("sha", "head123")).toString().toByteArray()
          ex.sendResponseHeaders(200, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        ex.requestMethod == "POST" && path == "/repos/octocat/deviceguard-apk-builder/git/blobs" -> {
          val resp = JSONObject().put("sha", "blob123").toString().toByteArray()
          ex.sendResponseHeaders(201, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        ex.requestMethod == "POST" && path == "/repos/octocat/deviceguard-apk-builder/git/trees" -> {
          val resp = JSONObject().put("sha", "tree123").toString().toByteArray()
          ex.sendResponseHeaders(201, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        ex.requestMethod == "POST" && path == "/repos/octocat/deviceguard-apk-builder/git/commits" -> {
          val resp = JSONObject().put("sha", "commit999").toString().toByteArray()
          ex.sendResponseHeaders(201, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        (ex.requestMethod == "PATCH" || (ex.requestMethod == "POST" && ex.requestHeaders.getFirst("X-HTTP-Method-Override") == "PATCH")) &&
          path == "/repos/octocat/deviceguard-apk-builder/git/refs/heads/main" -> {
          val resp = JSONObject().put("ref", "refs/heads/main").toString().toByteArray()
          ex.sendResponseHeaders(200, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        ex.requestMethod == "POST" && path.endsWith("/dispatches") -> {
          ex.sendResponseHeaders(204, -1)
        }
        ex.requestMethod == "GET" && path == "/repos/octocat/deviceguard-apk-builder/actions/runs" -> {
          val run = JSONObject()
            .put("id", 777L)
            .put("head_sha", "commit999")
            .put("status", "completed")
            .put("conclusion", "success")
            .put("html_url", "https://github.com/octocat/deviceguard-apk-builder/actions/runs/777")
          val resp = JSONObject().put("workflow_runs", JSONArray().put(run)).toString().toByteArray()
          ex.sendResponseHeaders(200, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        ex.requestMethod == "GET" && path == "/repos/octocat/deviceguard-apk-builder/actions/runs/777/artifacts" -> {
          val port = server.address.port
          val art = JSONObject().put("archive_download_url", "http://127.0.0.1:$port/download/artifact.zip")
          val resp = JSONObject().put("artifacts", JSONArray().put(art)).toString().toByteArray()
          ex.sendResponseHeaders(200, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        ex.requestMethod == "GET" && path == "/download/artifact.zip" -> {
          val port = server.address.port
          ex.responseHeaders.add("Location", "http://127.0.0.1:$port/cdn/blob.zip")
          ex.sendResponseHeaders(302, -1)
        }
        ex.requestMethod == "GET" && path == "/cdn/blob.zip" -> {
          // Verify Authorization header is stripped on redirect
          assertEquals(null, ex.requestHeaders.getFirst("Authorization"))
          ex.sendResponseHeaders(200, artifactZipBytes.size.toLong())
          ex.responseBody.use { it.write(artifactZipBytes) }
        }
        else -> ex.sendResponseHeaders(404, -1)
      }
    }
    server.start()
    try {
      val builder = GitHubCloudApkBuilder(
        context = context,
        githubApiBase = "http://127.0.0.1:${server.address.port}",
        pollIntervalMs = 10L,
        maxPollAttempts = 3,
      )

      // Offline guard check
      val blocked = builder.buildApkViaGitHubActions(
        zipUri = Uri.fromFile(projZip),
        analysis = analysis,
        githubToken = "ghp_mock",
        repoNameInput = "deviceguard-apk-builder",
        offlineMode = true,
        onProgress = {},
      )
      assertTrue(blocked.isFailure)

      // Full online build check
      val built = builder.buildApkViaGitHubActions(
        zipUri = Uri.fromFile(projZip),
        analysis = analysis,
        githubToken = "ghp_mock",
        repoNameInput = "deviceguard-apk-builder",
        offlineMode = false,
        onProgress = {},
      ).getOrThrow()

      assertTrue(built.apkFile.exists())
      assertEquals(builtApkBytes.toList(), built.apkFile.readBytes().toList())
    } finally {
      server.stop(0)
    }
  }
}
