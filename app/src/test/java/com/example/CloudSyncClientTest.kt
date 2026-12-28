package com.example

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.BackupPayloadBundle
import com.example.core.backup.CloudSecretVault
import com.example.core.backup.CloudSyncClient
import com.example.core.backup.LocalBackupManager
import com.example.data.CloudProviderMode
import com.example.data.ThemeMode
import com.example.data.UserPreferencesRepository
import com.example.data.UserSettings
import com.example.data.local.DeviceGuardDatabase
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.first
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
class CloudSyncClientTest {

  private fun sampleBundle(themeMode: ThemeMode = ThemeMode.AMOLED): BackupPayloadBundle {
    val innerJson = JSONObject().apply {
      put("formatVersion", 1)
      put("settings", JSONObject().put("themeMode", themeMode.name))
      put("scans", JSONArray())
      put("malwareLogs", JSONArray())
      put("checklist", JSONArray())
      put("conversations", JSONArray())
      put("messages", JSONArray())
    }.toString()
    val bytes = innerJson.toByteArray(Charsets.UTF_8)
    val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    return BackupPayloadBundle(
      json = innerJson,
      checksumSha256 = sha,
      scanCount = 0,
      malwareLogCount = 0,
      chatCount = 0,
      checklistCount = 0,
      sizeBytes = bytes.size,
    )
  }

  @Test
  fun `secret vault round-trips token strings cleanly`() {
    val raw = "ghp_ExampleToken1234567890"
    val stored = CloudSecretVault.encrypt(raw)
    assertTrue(stored.isNotBlank())
    assertEquals(raw, CloudSecretVault.decrypt(stored))
  }

  @Test
  fun `offline mode blocks cloud test, push, and pull`() = runTest {
    val client = CloudSyncClient()
    val settings = UserSettings(
      offlineMode = true,
      cloudProviderMode = CloudProviderMode.GITHUB_GIST,
      githubToken = "ghp_test",
    )
    assertTrue(client.testConnection(settings).isFailure)
    assertTrue(client.pushBackup(settings, sampleBundle()).isFailure)
    assertTrue(client.pullBackup(settings).isFailure)
  }

  @Test
  fun `github gist push and pull round-trip with sha256 restore`() = runTest {
    val storedContent = AtomicReference<String>("")
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/") { ex ->
      val path = ex.requestURI.path
      val reqBody = ex.requestBody.bufferedReader().readText()
      when {
        ex.requestMethod == "POST" && path == "/gists" -> {
          val obj = JSONObject(reqBody)
          val content = obj.getJSONObject("files").getJSONObject(CloudSyncClient.GIST_FILENAME).getString("content")
          storedContent.set(content)
          val resp = JSONObject().put("id", "gist_abc123").toString().toByteArray()
          ex.sendResponseHeaders(201, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        ex.requestMethod == "GET" && path == "/gists/gist_abc123" -> {
          val respObj = JSONObject().put("id", "gist_abc123").put(
            "files",
            JSONObject().put(
              CloudSyncClient.GIST_FILENAME,
              JSONObject().put("content", storedContent.get()).put("truncated", false),
            ),
          )
          val resp = respObj.toString().toByteArray()
          ex.sendResponseHeaders(200, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        else -> ex.sendResponseHeaders(404, -1)
      }
    }
    server.start()
    try {
      val baseUrl = "http://127.0.0.1:${server.address.port}"
      val client = CloudSyncClient(githubApiBase = baseUrl)
      val settings = UserSettings(
        cloudProviderMode = CloudProviderMode.GITHUB_GIST,
        githubToken = "ghp_mock_token",
      )

      val pushRes = client.pushBackup(settings, sampleBundle(ThemeMode.AMOLED)).getOrThrow()
      assertEquals("gist_abc123", pushRes.updatedGistId)

      val pullRes = client.pullBackup(settings.copy(githubGistId = "gist_abc123")).getOrThrow()

      val context = ApplicationProvider.getApplicationContext<Context>()
      val prefs = UserPreferencesRepository(context)
      val dao = DeviceGuardDatabase.getInstance(context).deviceGuardDao()
      val manager = LocalBackupManager(context, dao, prefs)
      val restored = manager.restoreFromCloudEnvelopeOrRaw(pullRes.rawJson).getOrThrow()
      assertTrue(restored.verifiedChecksum)
      assertTrue(restored.preferencesRestored)
      assertEquals(ThemeMode.AMOLED, prefs.userSettings.first().themeMode)
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `github repo commit and pull decodes base64 content`() = runTest {
    val storedB64 = AtomicReference<String>("")
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/") { ex ->
      val reqBody = ex.requestBody.bufferedReader().readText()
      when (ex.requestMethod) {
        "GET" -> {
          if (storedB64.get().isEmpty()) {
            ex.sendResponseHeaders(404, -1)
          } else {
            val resp = JSONObject()
              .put("sha", "deadbeef")
              .put("content", storedB64.get())
              .toString()
              .toByteArray()
            ex.sendResponseHeaders(200, resp.size.toLong())
            ex.responseBody.use { it.write(resp) }
          }
        }
        "PUT" -> {
          val obj = JSONObject(reqBody)
          storedB64.set(obj.getString("content"))
          val resp = JSONObject().put("content", JSONObject().put("sha", "deadbeef")).toString().toByteArray()
          ex.sendResponseHeaders(201, resp.size.toLong())
          ex.responseBody.use { it.write(resp) }
        }
        else -> ex.sendResponseHeaders(405, -1)
      }
    }
    server.start()
    try {
      val client = CloudSyncClient(githubApiBase = "http://127.0.0.1:${server.address.port}")
      val settings = UserSettings(
        cloudProviderMode = CloudProviderMode.GITHUB_REPO,
        githubToken = "ghp_repo_token",
        githubRepoOwnerSlashName = "octocat/deviceguard-backups",
      )
      client.pushBackup(settings, sampleBundle()).getOrThrow()
      val pulled = client.pullBackup(settings).getOrThrow()
      assertTrue(JSONObject(pulled.rawJson).has("payloadJson"))
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `webdav basic auth and supabase postgrest sync work end to end`() = runTest {
    val webdavStore = AtomicReference<String>("")
    val supabaseRow = AtomicReference<String>("")
    val sawBasicHeader = AtomicReference<String>("")

    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/dav/") { ex ->
      sawBasicHeader.set(ex.requestHeaders.getFirst("Authorization") ?: "")
      when (ex.requestMethod) {
        "PUT" -> {
          webdavStore.set(ex.requestBody.bufferedReader().readText())
          ex.sendResponseHeaders(201, -1)
        }
        "GET" -> {
          val bytes = webdavStore.get().toByteArray()
          ex.sendResponseHeaders(200, bytes.size.toLong())
          ex.responseBody.use { it.write(bytes) }
        }
        else -> ex.sendResponseHeaders(405, -1)
      }
    }
    server.createContext("/rest/v1/") { ex ->
      when (ex.requestMethod) {
        "POST" -> {
          val row = JSONObject(ex.requestBody.bufferedReader().readText())
          supabaseRow.set(row.getString("payload_json"))
          ex.sendResponseHeaders(201, -1)
        }
        "GET" -> {
          val bytes = JSONArray().put(JSONObject().put("payload_json", supabaseRow.get())).toString().toByteArray()
          ex.sendResponseHeaders(200, bytes.size.toLong())
          ex.responseBody.use { it.write(bytes) }
        }
        else -> ex.sendResponseHeaders(405, -1)
      }
    }
    server.start()
    try {
      val base = "http://127.0.0.1:${server.address.port}"
      val client = CloudSyncClient()

      val davSettings = UserSettings(
        cloudProviderMode = CloudProviderMode.WEBDAV,
        customCloudUrl = "$base/dav/",
        customCloudUsername = "chris",
        customCloudSecret = "app-pass-123",
      )
      client.pushBackup(davSettings, sampleBundle()).getOrThrow()
      val expectedAuth = "Basic " + Base64.encodeToString("chris:app-pass-123".toByteArray(), Base64.NO_WRAP)
      assertEquals(expectedAuth, sawBasicHeader.get())
      val davPulled = client.pullBackup(davSettings).getOrThrow()
      assertTrue(JSONObject(davPulled.rawJson).has("payloadJson"))

      val supaSettings = UserSettings(
        cloudProviderMode = CloudProviderMode.SUPABASE,
        customCloudUrl = base,
        customCloudUsername = "deviceguard_backups",
        customCloudSecret = "sb_secret_key",
        customCloudSlotOrHeader = "pixel_main",
      )
      client.pushBackup(supaSettings, sampleBundle()).getOrThrow()
      val supaPulled = client.pullBackup(supaSettings).getOrThrow()
      assertTrue(JSONObject(supaPulled.rawJson).has("payloadJson"))
    } finally {
      server.stop(0)
    }
  }
}
