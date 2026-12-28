package com.example.core.ai

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class OnlineAiResult(
  val text: String,
  val modelUsed: String,
  val latencyMs: Long,
)

/**
 * Pure Kotlin HTTPS REST client (zero Firebase, zero Google Services plugin, zero build secrets)
 * so GitHub Actions APK builds work 100% out-of-the-box. Strictly OFF by default and blocked when
 * Offline Mode is active.
 */
class OnlineAiClient {

  suspend fun generateContent(
    apiKey: String,
    model: String,
    systemInstruction: String,
    prompt: String,
    historyPairs: List<Pair<String, String>>,
    isAppBuilderMode: Boolean,
  ): Result<OnlineAiResult> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanKey = apiKey.trim()
      require(cleanKey.isNotEmpty()) { "Enter a Gemini API key in Online AI Settings first." }
      val cleanModel = model.trim().ifBlank { "gemini-2.5-flash" }
      val t0 = System.currentTimeMillis()

      val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$cleanKey"
      val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15_000
        readTimeout = 45_000
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
      }

      val effectiveSystem = if (isAppBuilderMode) {
        """
        $systemInstruction

        CRITICAL OUTPUT FORMAT FOR FULL BUILD PACKAGING:
        Output complete, compilable Kotlin/Gradle/XML files wrapped with exact markers:
        === FILE: app/src/main/java/com/deviceguard/generated/app/MainActivity.kt ===
        ...complete Kotlin Compose code using ComponentActivity, enableEdgeToEdge(), MaterialTheme...
        === FILE: app/src/main/res/values/strings.xml ===
        ...strings.xml...
        Keep all code Play-compliant, modern Material 3, and free of placeholder TODOs.
        """.trimIndent()
      } else {
        systemInstruction
      }

      val contents = JSONArray()
      historyPairs.takeLast(8).forEach { (role, text) ->
        val mappedRole = if (role == "user") "user" else "model"
        contents.put(
          JSONObject()
            .put("role", mappedRole)
            .put("parts", JSONArray().put(JSONObject().put("text", text.take(2500))))
        )
      }
      contents.put(
        JSONObject()
          .put("role", "user")
          .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
      )

      val payload = JSONObject().apply {
        if (effectiveSystem.isNotBlank()) {
          put(
            "systemInstruction",
            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", effectiveSystem))),
          )
        }
        put("contents", contents)
      }

      OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { w ->
        w.write(payload.toString())
      }

      val code = conn.responseCode
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val raw = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
      conn.disconnect()

      if (code !in 200..299) {
        val errMsg = runCatching {
          JSONObject(raw).optJSONObject("error")?.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "HTTP $code"
        throw IllegalStateException("Online AI error ($code): $errMsg")
      }

      val root = JSONObject(raw)
      val candidates = root.optJSONArray("candidates")
      val parts = candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
      val text = buildString {
        if (parts != null) {
          for (i in 0 until parts.length()) {
            val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
            if (partText.isNotEmpty()) append(partText)
          }
        }
      }.trim()

      require(text.isNotEmpty()) { "Online AI returned an empty response." }
      OnlineAiResult(
        text = text,
        modelUsed = cleanModel,
        latencyMs = (System.currentTimeMillis() - t0).coerceAtLeast(1L),
      )
    }
  }
}
