package com.example.core.ai

import android.content.Context
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class OfflineBrainStats(
  val totalKnowledgeChunks: Int,
  val userTrainedChunks: Int,
  val vocabularySize: Int,
  val trigramStates: Int,
  val embeddingDims: Int = 128,
  val lastLatencyMs: Long = 0L,
  val lastIntentLabel: String = "Ready",
  val lastTopCosine: Float = 0f,
)

data class OfflineAiResponse(
  val text: String,
  val intentLabel: String,
  val confidence: Float,
  val topCosineScore: Float,
  val matchedTitles: List<String>,
  val latencyMs: Long,
  val generatedProject: GeneratedAppProject? = null,
)

private data class KnowledgeChunk(
  val id: String,
  val domain: String,
  val title: String,
  val body: String,
  val isUserTrained: Boolean = false,
  val tokens: List<String> = emptyList(),
  val vector: FloatArray = FloatArray(128),
)

private enum class ReasoningIntent(val label: String) {
  MATH_SOLVER("Symbolic Math & Converter"),
  CODE_ANALYZER("Code & Build Diagnostic"),
  SECURITY_TRIAGE("Security & Malware Triage"),
  TEXT_SUMMARIZER("TextRank Summarizer"),
  APP_ARCHITECT("Compose App Architect"),
  SHELL_HELPER("Linux / ADB / Windows Shell"),
  DEVICE_ADVISOR("Device & VM Telemetry"),
  CREATIVE_MARKOV("Local N-Gram Synthesis"),
  HYBRID_RAG("Hybrid Vector + BM25 RAG"),
}

class OfflineAiEngine(private val context: Context) {

  private val appBuilder by lazy { OfflineAppProjectBuilder(context) }

  private val brainDir: File
    get() = File(context.filesDir, "offline_ai").apply { mkdirs() }

  private val customCorpusFile: File
    get() = File(brainDir, "user_corpus.json")

  private val dims = 128
  private var builtInChunks: List<KnowledgeChunk> = emptyList()
  private var userChunks: MutableList<KnowledgeChunk> = mutableListOf()
  private val idfMap = HashMap<String, Float>()
  private val trigramModel = HashMap<Pair<String, String>, MutableMap<String, Int>>()
  private var lastLatencyMs = 0L
  private var lastIntent = "Ready"
  private var lastTopCosine = 0f
  private var initialized = false

  suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
    if (initialized) return@withContext
    builtInChunks = BuiltInKnowledgeSeed.map { (domain, title, body) ->
      buildChunk(id = "builtin_${title.hashCode()}", domain = domain, title = title, body = body, isUser = false)
    }
    userChunks = loadUserChunksLocked().toMutableList()
    rebuildIndicesLocked()
    initialized = true
  }

  suspend fun getBrainStats(): OfflineBrainStats = withContext(Dispatchers.IO) {
    ensureInitialized()
    OfflineBrainStats(
      totalKnowledgeChunks = builtInChunks.size + userChunks.size,
      userTrainedChunks = userChunks.size,
      vocabularySize = idfMap.size,
      trigramStates = trigramModel.size,
      embeddingDims = dims,
      lastLatencyMs = lastLatencyMs,
      lastIntentLabel = lastIntent,
      lastTopCosine = lastTopCosine,
    )
  }

  suspend fun trainOnDocument(title: String, rawText: String): OfflineBrainStats = withContext(Dispatchers.IO) {
    ensureInitialized()
    val cleanTitle = title.trim().ifBlank { "Custom Note ${userChunks.size + 1}" }.take(64)
    val cleanBody = rawText.trim().take(12_000)
    if (cleanBody.isNotEmpty()) {
      // Split large training notes into overlapping semantic chunks for sharper RAG recall
      val paragraphs = cleanBody.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.length >= 12 }
      val segments = if (paragraphs.isNotEmpty()) paragraphs else listOf(cleanBody)
      segments.take(20).forEachIndexed { idx, seg ->
        val chunkTitle = if (segments.size == 1) cleanTitle else "$cleanTitle (#${idx + 1})"
        userChunks.add(
          buildChunk(
            id = "user_${System.currentTimeMillis()}_$idx",
            domain = "User Trained",
            title = chunkTitle,
            body = seg,
            isUser = true,
          ),
        )
      }
      saveUserChunksLocked()
      rebuildIndicesLocked()
    }
    getBrainStats()
  }

  suspend fun clearUserTraining(): OfflineBrainStats = withContext(Dispatchers.IO) {
    ensureInitialized()
    userChunks.clear()
    runCatching { customCorpusFile.delete() }
    rebuildIndicesLocked()
    getBrainStats()
  }

  suspend fun generateResponse(
    modeId: String,
    prompt: String,
    historyPairs: List<Pair<String, String>>,
    liveDeviceSummary: String? = null,
    onStreamChunk: (suspend (String) -> Unit)? = null,
  ): OfflineAiResponse = withContext(Dispatchers.IO) {
    ensureInitialized()
    val t0 = System.currentTimeMillis()
    val cleanPrompt = prompt.trim()

    // 1. Classify intent using softmax weighted feature scoring
    val (intent, confidence) = classifyIntent(modeId, cleanPrompt)

    // 2. Hybrid Vector + BM25 search across built-in corpus, user-trained memory, and live history
    val queryTokens = tokenize(cleanPrompt)
    val queryVec = embedTokens(queryTokens)
    val allChunks = builtInChunks + userChunks
    val scored = allChunks.map { chunk ->
      val cosScore = cosine(queryVec, chunk.vector)
      val bm25 = bm25Score(queryTokens, chunk)
      val userBoost = if (chunk.isUserTrained) 0.10f else 0f
      val combined = cosScore * 0.62f + (bm25 / (bm25 + 2.5f)) * 0.38f + userBoost
      Triple(chunk, combined, cosScore) to bm25
    }.sortedByDescending { it.first.second }

    // Strict relevance gate: prevent cos=0.12 noise from leaking into answers
    val topMatches = scored
      .filter { (triple, bm25) ->
        val (chunk, _, cos) = triple
        cos >= 0.28f || (chunk.isUserTrained && cos >= 0.22f) || (bm25 >= 2.2f && cos >= 0.20f)
      }
      .take(4)
      .map { (triple, _) -> triple.first to triple.second }
    val topCos = scored.firstOrNull { (triple, _) ->
      topMatches.any { it.first.id == triple.first.id }
    }?.first?.third ?: 0f

    // 3. Execute specialized symbolic/analytic engine based on intent
    var builtProject: GeneratedAppProject? = null
    val answerBody = when (intent) {
      ReasoningIntent.MATH_SOLVER -> solveMathAndConversions(cleanPrompt, topMatches.map { it.first })
      ReasoningIntent.CODE_ANALYZER -> analyzeCodeOrBuildLog(cleanPrompt, topMatches.map { it.first })
      ReasoningIntent.TEXT_SUMMARIZER -> summarizeWithTextRank(cleanPrompt)
      ReasoningIntent.SECURITY_TRIAGE -> triageSecurityEvidence(cleanPrompt, liveDeviceSummary, topMatches.map { it.first })
      ReasoningIntent.APP_ARCHITECT -> {
        val project = appBuilder.buildFullProjectZip(cleanPrompt)
        builtProject = project
        project.summaryMarkdown
      }
      ReasoningIntent.SHELL_HELPER -> generateShellSolution(cleanPrompt, topMatches.map { it.first })
      ReasoningIntent.DEVICE_ADVISOR -> adviseDeviceHealth(cleanPrompt, liveDeviceSummary, topMatches.map { it.first })
      ReasoningIntent.CREATIVE_MARKOV -> generateMarkovAndRagSynthesis(cleanPrompt, topMatches.map { it.first })
      ReasoningIntent.HYBRID_RAG -> synthesizeHybridRagResponse(
        prompt = cleanPrompt,
        matches = topMatches,
        historyPairs = historyPairs,
        liveDeviceSummary = liveDeviceSummary,
      )
    }

    val elapsed = (System.currentTimeMillis() - t0).coerceAtLeast(4L)
    lastLatencyMs = elapsed
    lastIntent = intent.label
    lastTopCosine = topCos

    val traceHeader = buildString {
      append("[Offline Neural Engine • ${intent.label} • ${(confidence * 100).toInt()}% conf")
      if (topMatches.isNotEmpty()) {
        append(" • RAG cos=${String.format(Locale.US, "%.2f", topCos)}")
      }
      append(" • ${elapsed}ms]\n\n")
    }
    val fullResponse = traceHeader + answerBody

    // Stream word-by-word cleanly if callback provided
    if (onStreamChunk != null) {
      val words = fullResponse.split(' ')
      val acc = StringBuilder()
      words.forEachIndexed { idx, w ->
        if (idx > 0) acc.append(' ')
        acc.append(w)
        if (idx % 6 == 0 || idx == words.lastIndex) {
          onStreamChunk(acc.toString())
        }
      }
    }

    OfflineAiResponse(
      text = fullResponse,
      intentLabel = intent.label,
      confidence = confidence,
      topCosineScore = topCos,
      matchedTitles = topMatches.map { it.first.title },
      latencyMs = elapsed,
      generatedProject = builtProject,
    )
  }

  private fun classifyIntent(modeId: String, prompt: String): Pair<ReasoningIntent, Float> {
    val lower = prompt.lowercase(Locale.US)
    val scores = EnumMapCompat.scores()

    // Explicit mode bias (kept moderate so natural questions can route to the right engine)
    when (modeId) {
      "virus" -> scores[ReasoningIntent.SECURITY_TRIAGE] = (scores[ReasoningIntent.SECURITY_TRIAGE] ?: 0f) + 0.6f
      "fixer" -> scores[ReasoningIntent.CODE_ANALYZER] = (scores[ReasoningIntent.CODE_ANALYZER] ?: 0f) + 1.4f
      "builder" -> scores[ReasoningIntent.APP_ARCHITECT] = (scores[ReasoningIntent.APP_ARCHITECT] ?: 0f) + 1.5f
    }

    val isGeneralQuestion = Regex("""^\s*(what|why|how|who|when|where|can|should|is|are|do|does|explain|tell me|hi|hello|hey)\b""")
      .containsMatchIn(lower)
    val hasThreatEvidence = Regex("""\b(eicar|sha256|sha-256|trojan|spyware|adware|dropper|phishing|bind_accessibility_service|system_alert_window|read_sms|receive_sms|request_install_packages|attached context|scan report|virus scan|malware report|zip-slip)\b""")
      .containsMatchIn(lower)
    val isAuditStatusQuery = Regex("""\b(audit|score|trust score|my phone|my device|fail|warn|caution)\b""")
      .containsMatchIn(lower)

    // Symbolic math detection
    val hasMathOps = Regex("""\d+\s*[\+\-\*\/\^%]\s*\d+""").containsMatchIn(lower) ||
      Regex("""\b(sqrt|sin|cos|tan|log|ln|solve|factor|entropy|hex|binary|convert)\b""").containsMatchIn(lower) ||
      Regex("""^\s*[0-9x\+\-\*\/\^\(\)\.\s=]+$""").matches(lower)
    if (hasMathOps) scores[ReasoningIntent.MATH_SOLVER] = (scores[ReasoningIntent.MATH_SOLVER] ?: 0f) + 2.8f

    // Summarizer detection
    if (prompt.length > 520 || lower.startsWith("summarize") || "tl;dr" in lower || "key points" in lower) {
      scores[ReasoningIntent.TEXT_SUMMARIZER] = (scores[ReasoningIntent.TEXT_SUMMARIZER] ?: 0f) + 2.5f
    }

    // Code / stacktrace / build error detection
    if (Regex("""\b(exception|error:|gradle|kotlin|compose|build failed|unresolved|compile|stacktrace|manifest|xml|json|kt)\b""").containsMatchIn(lower) ||
      "{" in prompt && "}" in prompt
    ) {
      scores[ReasoningIntent.CODE_ANALYZER] = (scores[ReasoningIntent.CODE_ANALYZER] ?: 0f) + 2.2f
    }

    // Security triage detection: only trigger strongly on actual threat signals / scan reports
    if (hasThreatEvidence) {
      scores[ReasoningIntent.SECURITY_TRIAGE] = (scores[ReasoningIntent.SECURITY_TRIAGE] ?: 0f) + 2.4f
    } else if (Regex("""\b(virus|malware|spoof|user ca|certificate)\b""").containsMatchIn(lower) && !isGeneralQuestion) {
      scores[ReasoningIntent.SECURITY_TRIAGE] = (scores[ReasoningIntent.SECURITY_TRIAGE] ?: 0f) + 1.8f
    } else if (isAuditStatusQuery && ("security" in lower || "safe" in lower || "risk" in lower)) {
      scores[ReasoningIntent.SECURITY_TRIAGE] = (scores[ReasoningIntent.SECURITY_TRIAGE] ?: 0f) + 1.4f
    }

    // App builder detection
    if (Regex("""\b(build a |create an app|app blueprint|scaffold|mainactivity|make an android app)\b""").containsMatchIn(lower)) {
      scores[ReasoningIntent.APP_ARCHITECT] = (scores[ReasoningIntent.APP_ARCHITECT] ?: 0f) + 2.4f
    }

    // Shell command helper
    if (Regex("""\b(bash|linux|termux|proot|adb|fastboot|terminal|ubuntu|command|powershell|cmd|chmod|grep|awk)\b""").containsMatchIn(lower)) {
      scores[ReasoningIntent.SHELL_HELPER] = (scores[ReasoningIntent.SHELL_HELPER] ?: 0f) + 2.0f
    }

    // Device / battery / RAM advisor
    if (Regex("""\b(battery|ram|memory|storage|fps|refresh|hz|gaming|thermal|overheat|microg|revanced|vm|sandbox|phone)\b""").containsMatchIn(lower) &&
      !Regex("""\b(root|magisk|bootloader|unroot)\b""").containsMatchIn(lower)
    ) {
      scores[ReasoningIntent.DEVICE_ADVISOR] = (scores[ReasoningIntent.DEVICE_ADVISOR] ?: 0f) + 1.8f
    }

    // Creative Markov continuation
    if (Regex("""\b(continue|brainstorm|generate text|story|write about|improvise|markov)\b""").containsMatchIn(lower)) {
      scores[ReasoningIntent.CREATIVE_MARKOV] = (scores[ReasoningIntent.CREATIVE_MARKOV] ?: 0f) + 2.1f
    }

    // Hybrid RAG wins cleanly for conceptual questions ("why root?", "how does Play Integrity work?", etc.)
    scores[ReasoningIntent.HYBRID_RAG] = (scores[ReasoningIntent.HYBRID_RAG] ?: 0f) + if (isGeneralQuestion) 1.7f else 1.1f

    // Softmax normalization
    val maxLogit = scores.values.maxOrNull() ?: 0f
    var sumExp = 0.0
    val probs = HashMap<ReasoningIntent, Float>()
    scores.forEach { (k, v) ->
      val e = exp((v - maxLogit).toDouble())
      sumExp += e
      probs[k] = e.toFloat()
    }
    var best = ReasoningIntent.HYBRID_RAG
    var bestProb = 0f
    probs.forEach { (k, v) ->
      val p = (v / sumExp.toFloat())
      if (p > bestProb) {
        bestProb = p
        best = k
      }
    }
    return best to bestProb
  }

  private fun solveMathAndConversions(prompt: String, ragDocs: List<KnowledgeChunk>): String {
    val lower = prompt.lowercase(Locale.US).trim()
    val out = StringBuilder()

    // Check Shannon Entropy request
    if (lower.startsWith("entropy ")) {
      val sample = prompt.substringAfter(" ").trim()
      val e = shannonEntropy(sample)
      return "Shannon Entropy Analysis:\n• Input length: ${sample.length} chars\n• Entropy: ${String.format(Locale.US, "%.4f", e)} bits/char\n• Total information: ${String.format(Locale.US, "%.2f", e * sample.length)} bits\n" +
        if (e > 4.2) "• Assessment: High randomness (looks like a key, hash, or encrypted token)." else "• Assessment: Normal structured text."
    }

    // Prime factorization
    val factorMatch = Regex("""\bfactor(?:ize)?\s+(\d+)\b""").find(lower)
    if (factorMatch != null) {
      val n = factorMatch.groupValues[1].toLongOrNull()?.coerceIn(2L, 1_000_000_000_000L)
      if (n != null) {
        val factors = primeFactors(n)
        return "Prime Factorization of $n:\n• Factors: ${factors.joinToString(" × ")}\n• ${if (factors.size == 1) "$n is a PRIME number." else "$n is composite (${factors.distinct().size} distinct prime factors)."}"
      }
    }

    // Base conversion: hex / binary / decimal
    val hexLiteral = Regex("""0x([0-9a-f]+)""").find(lower)
    if (hexLiteral != null) {
      val dec = hexLiteral.groupValues[1].toLongOrNull(16)
      if (dec != null) {
        return "Base Conversion for 0x${hexLiteral.groupValues[1].uppercase()}:\n• Decimal: $dec\n• Binary: 0b${dec.toString(2)}\n• Octal: 0o${dec.toString(8)}"
      }
    }
    val binLiteral = Regex("""0b([01]+)""").find(lower)
    if (binLiteral != null) {
      val dec = binLiteral.groupValues[1].toLongOrNull(2)
      if (dec != null) {
        return "Base Conversion for 0b${binLiteral.groupValues[1]}:\n• Decimal: $dec\n• Hex: 0x${dec.toString(16).uppercase()}\n• Octal: 0o${dec.toString(8)}"
      }
    }

    // Linear equation solver: ax + b = c
    val eqMatch = Regex("""([+-]?\s*\d*\.?\d*)\s*x\s*([+-]\s*\d+\.?\d*)?\s*=\s*([+-]?\s*\d+\.?\d*)""").find(lower.replace(" ", ""))
    if (eqMatch != null) {
      val aRaw = eqMatch.groupValues[1]
      val a = when (aRaw) {
        "", "+" -> 1.0
        "-" -> -1.0
        else -> aRaw.toDoubleOrNull() ?: 1.0
      }
      val b = eqMatch.groupValues[2].ifEmpty { "0" }.toDoubleOrNull() ?: 0.0
      val c = eqMatch.groupValues[3].toDoubleOrNull() ?: 0.0
      if (abs(a) > 1e-12) {
        val x = (c - b) / a
        out.appendLine("Linear Equation Solver:")
        out.appendLine("1. Given: ${a}x ${if (b >= 0) "+ $b" else "- ${abs(b)}"} = $c")
        out.appendLine("2. Isolate x term: ${a}x = ${c - b}")
        out.appendLine("3. Divide by $a → x = ${formatNumber(x)}")
        return out.toString().trim()
      }
    }

    // Expression parser
    val exprCandidate = extractMathExpression(prompt)
    val evaluated = exprCandidate?.let { runCatching { MathParser(it).parse() }.getOrNull() }
    if (evaluated != null && !evaluated.isNaN() && !evaluated.isInfinite()) {
      out.appendLine("Symbolic Expression Result:")
      out.appendLine("• Expression: $exprCandidate")
      out.appendLine("• Exact value: ${formatNumber(evaluated)}")
      val asLong = evaluated.toLong()
      if (abs(evaluated - asLong) < 1e-9 && asLong in 0..10_000_000L) {
        out.appendLine("• Hex: 0x${asLong.toString(16).uppercase()}  •  Binary: 0b${asLong.toString(2)}")
      }
      return out.toString().trim()
    }

    return buildString {
      appendLine("Symbolic Math Engine couldn't parse a single isolated expression from your prompt, so here is what I support directly offline:")
      appendLine("• Arithmetic & trig: e.g. (128 * 4.5) + sqrt(144) or sin(pi / 4)")
      appendLine("• Algebra: e.g. 3x + 7 = 22")
      appendLine("• Number theory & crypto: factor 840, entropy MySecretPass!, 0xFF, 0b101101")
      if (ragDocs.isNotEmpty()) {
        appendLine()
        appendLine("Related Knowledge:")
        ragDocs.take(2).forEach { appendLine("• ${it.title}: ${it.body.take(220)}") }
      }
    }.trim()
  }

  private fun analyzeCodeOrBuildLog(prompt: String, ragDocs: List<KnowledgeChunk>): String {
    val lines = prompt.lines()
    val diagnostics = mutableListOf<String>()

    val lower = prompt.lowercase(Locale.US)
    if ("default firebaseapp is not initialized" in lower) {
      diagnostics += "Root Cause: Firebase API was called in a build without google-services.json initialized. Fix: Guard all FirebaseApp.getApps(context).isNotEmpty() checks or move the feature to an offline engine."
    }
    if ("unresolved reference" in lower) {
      val sym = Regex("""unresolved reference[:\s']+(\w+)""", RegexOption.IGNORE_CASE).find(prompt)?.groupValues?.getOrNull(1)
      diagnostics += "Unresolved Kotlin symbol${if (sym != null) " '$sym'" else ""}: verify missing import, string resource in strings.xml, or renamed parameter."
    }
    if ("no matching client found for package name" in lower || "applicationid" in lower && "google-services" in lower) {
      diagnostics += "Package Mismatch: The applicationId in app/build.gradle.kts must match the package_name inside google-services.json (or use MissingGoogleServicesStrategy.WARN and guard Firebase calls)."
    }
    if ("keystore file" in lower && "not found" in lower) {
      diagnostics += "Missing debug.keystore in CI: generate a CI debug keystore automatically with keytool when debug.keystore is absent."
    }
    if ("duplicate class" in lower) {
      diagnostics += "Dependency Conflict: Two transitive libraries bundle the same classes. Run ./gradlew :app:dependencies and exclude the conflicting group/module."
    }

    // Static code / bracket & security audit
    val openParens = prompt.count { it == '(' } - prompt.count { it == ')' }
    val openBraces = prompt.count { it == '{' } - prompt.count { it == '}' }
    if (openParens != 0) diagnostics += "Syntax check: Unbalanced parentheses (delta = $openParens)."
    if (openBraces != 0) diagnostics += "Syntax check: Unbalanced curly braces (delta = $openBraces)."
    if (Regex("""(api[_-]?key|secret|password|token)\s*=\s*"[^"]{6,}" """, RegexOption.IGNORE_CASE).containsMatchIn(prompt)) {
      diagnostics += "Security warning: Potential hardcoded secret literal found — move secrets to BuildConfig / Secrets panel."
    }
    if ("http://" in lower && "localhost" !in lower && "127.0.0.1" !in lower) {
      diagnostics += "Security warning: Cleartext http:// URL detected — upgrade to https://."
    }
    if ("android:exported=\"true\"" in lower && "permission=" !in lower) {
      diagnostics += "Manifest check: Exported component without android:permission; confirm whether external apps really need access."
    }

    val errorLines = lines.filter { l ->
      val ll = l.lowercase(Locale.US)
      "e:" in ll || "error" in ll || "exception" in ll || "failed" in ll
    }.take(5)

    return buildString {
      appendLine("Offline Code & Build Diagnostic (${lines.size} lines analyzed):")
      if (diagnostics.isNotEmpty()) {
        appendLine()
        appendLine("Detected Findings & Fixes:")
        diagnostics.forEachIndexed { i, d -> appendLine("${i + 1}. $d") }
      }
      if (errorLines.isNotEmpty()) {
        appendLine()
        appendLine("Key Error Lines Extracted:")
        errorLines.forEach { appendLine("  > ${it.trim().take(160)}") }
      }
      if (diagnostics.isEmpty() && errorLines.isEmpty() && ragDocs.isNotEmpty()) {
        appendLine()
        appendLine("Matched Engineering Reference:")
        ragDocs.take(2).forEach { doc ->
          appendLine("• ${doc.title}:")
          appendLine("  ${doc.body}")
        }
      }
    }.trim()
  }

  private fun summarizeWithTextRank(prompt: String): String {
    val cleanInput = prompt.removePrefix("summarize:").removePrefix("Summarize:").trim()
    val rawSentences = cleanInput
      .split(Regex("(?<=[.!?\\n])\\s+"))
      .map { it.trim() }
      .filter { it.length >= 18 }
      .distinct()

    if (rawSentences.size <= 2) {
      val words = tokenize(cleanInput)
      val topTerms = words.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6).map { it.key }
      return "Text Analysis:\n• Words: ${words.size} | Unique terms: ${words.distinct().size}\n• Top keywords: ${topTerms.joinToString(", ")}\n• Summary: ${cleanInput.take(360)}"
    }

    val n = rawSentences.size.coerceAtMost(40)
    val sentList = rawSentences.take(n)
    val tokenSets = sentList.map { tokenize(it).toSet() }
    val sim = Array(n) { DoubleArray(n) }
    for (i in 0 until n) {
      for (j in 0 until n) {
        if (i != j && tokenSets[i].isNotEmpty() && tokenSets[j].isNotEmpty()) {
          val overlap = tokenSets[i].intersect(tokenSets[j]).size.toDouble()
          val denom = ln(tokenSets[i].size + 1.0) + ln(tokenSets[j].size + 1.0)
          sim[i][j] = if (denom > 0) overlap / denom else 0.0
        }
      }
    }

    // Power iteration TextRank (8 passes, damping d = 0.85)
    var scores = DoubleArray(n) { 1.0 / n }
    repeat(8) {
      val next = DoubleArray(n) { 0.15 / n }
      for (i in 0 until n) {
        var rowSum = 0.0
        for (k in 0 until n) rowSum += sim[i][k]
        if (rowSum > 0) {
          for (j in 0 until n) {
            next[j] += 0.85 * scores[i] * (sim[i][j] / rowSum)
          }
        }
      }
      scores = next
    }

    val topIndices = scores.indices.sortedByDescending { scores[it] }.take(4).sorted()
    val allKeywords = tokenize(cleanInput).groupingBy { it }.eachCount().entries
      .sortedByDescending { it.value }.take(7).map { it.key }

    return buildString {
      appendLine("TextRank Extractive Summary (${sentList.size} sentences → Top ${topIndices.size} key points):")
      appendLine()
      topIndices.forEach { idx ->
        appendLine("• ${sentList[idx]}")
      }
      appendLine()
      appendLine("Keywords: ${allKeywords.joinToString(", ")}")
    }.trim()
  }

  private fun triageSecurityEvidence(
    prompt: String,
    liveDeviceSummary: String?,
    ragDocs: List<KnowledgeChunk>,
  ): String {
    val lower = prompt.lowercase(Locale.US)
    val redFlags = mutableListOf<String>()
    val advice = mutableListOf<String>()

    if ("eicar" in lower) {
      redFlags += "EICAR Test String detected: harmless industry-standard antivirus verification test, NOT real malware."
    }
    if ("bind_accessibility_service" in lower || "accessibility" in lower) {
      redFlags += "Accessibility Service usage: high risk if found in unknown sideloaded APKs (can read screen & auto-tap UI)."
      advice += "Review Settings → Accessibility and revoke access for untrusted apps."
    }
    if ("request_install_packages" in lower) {
      redFlags += "Silent/dropper install permission (REQUEST_INSTALL_PACKAGES): can prompt installing secondary APKs."
    }
    if ("read_sms" in lower || "receive_sms" in lower || "otp" in lower) {
      redFlags += "SMS permission risk: only default dialer/SMS apps should read SMS; OTP stealers abuse this."
    }
    if ("user ca" in lower || "certificate" in lower) {
      redFlags += "User CA Certificate warning: allows inspecting encrypted HTTPS traffic if installed unexpectedly."
      advice += "Inspect Settings → Security → Encryption & credentials → User credentials."
    }
    if ("zip-slip" in lower || ".." in lower && "zip" in lower) {
      redFlags += "Zip-Slip Path Traversal marker: archive entries escaping target directory."
    }
    if ("fail" in lower || "warn" in lower) {
      advice += "Open the Restore tab and tackle FAIL checks before WARN items, then tap Re-verify."
    }

    // If no concrete threat red flags were matched, answer directly instead of dumping a rigid telemetry template
    if (redFlags.isEmpty() && advice.isEmpty()) {
      return buildString {
        if (ragDocs.isNotEmpty()) {
          appendLine(ragDocs.first().body)
          if (ragDocs.size > 1) {
            appendLine()
            appendLine("Related Guidance:")
            ragDocs.drop(1).take(2).forEach { appendLine("• ${it.title}: ${it.body.take(220)}") }
          }
        } else {
          appendLine("No known malware or high-risk permission indicators were detected in your message.")
          if (!liveDeviceSummary.isNullOrBlank() && ("scan" in lower || "status" in lower || "score" in lower || "device" in lower)) {
            appendLine()
            appendLine("Current Device Snapshot: $liveDeviceSummary")
          }
          appendLine()
          appendLine("To run a real security triage, paste an APK permission list, Virus Lab scan report, SHA-256 hash, or stacktrace — or ask a direct question about rooting, Play Integrity, microG, or Gradle builds.")
        }
      }.trim()
    }

    return buildString {
      val level = when {
        redFlags.size >= 2 -> "HIGH ATTENTION"
        redFlags.size == 1 -> "MODERATE / VERIFY"
        else -> "INFO / GUIDANCE"
      }
      appendLine("Security Triage — Level: $level")
      if (!liveDeviceSummary.isNullOrBlank()) {
        appendLine("Host Audit Snapshot: $liveDeviceSummary")
      }
      if (redFlags.isNotEmpty()) {
        appendLine()
        appendLine("Signals Matched:")
        redFlags.forEach { appendLine("• $it") }
      }
      if (advice.isNotEmpty()) {
        appendLine()
        appendLine("Recommended Next Steps:")
        advice.forEachIndexed { idx, a -> appendLine("${idx + 1}. $a") }
      }
      if (ragDocs.isNotEmpty()) {
        appendLine()
        appendLine("Relevant Knowledge:")
        ragDocs.take(2).forEach { appendLine("• ${it.title}: ${it.body}") }
      }
    }.trim()
  }

  private fun synthesizeComposeBlueprint(prompt: String): String {
    val cleanTopic = prompt.replace(Regex("[^a-zA-Z0-9 ]"), " ").trim().take(40).ifBlank { "Utility" }
    val appClass = cleanTopic.split(Regex("\\s+")).take(2).joinToString("") {
      it.replaceFirstChar { c -> c.uppercase() }
    }.ifBlank { "Tool" }
    val pkg = "com.example.${appClass.lowercase(Locale.US)}"
    return buildString {
      appendLine("1. APP OVERVIEW")
      appendLine("• Name: $cleanTopic")
      appendLine("• Package: $pkg (minSdk 24, targetSdk 35, 100% offline Jetpack Compose Material 3)")
      appendLine()
      appendLine("2. ANDROIDMANIFEST.XML PERMISSIONS")
      appendLine("• Zero dangerous runtime permissions required by default (keeps app Play-compliant & private).")
      appendLine()
      appendLine("3. GRADLE DEPENDENCIES (build.gradle.kts)")
      appendLine("  implementation(platform(libs.androidx.compose.bom))")
      appendLine("  implementation(libs.androidx.activity.compose)")
      appendLine("  implementation(libs.androidx.compose.material3)")
      appendLine()
      appendLine("4. MAINACTIVITY.KT (Ready-to-Build Scaffold)")
      appendLine("  class MainActivity : ComponentActivity() {")
      appendLine("    override fun onCreate(savedInstanceState: Bundle?) {")
      appendLine("      super.onCreate(savedInstanceState)")
      appendLine("      enableEdgeToEdge()")
      appendLine("      setContent { MaterialTheme { ${appClass}Screen() } }")
      appendLine("    }")
      appendLine("  }")
      appendLine()
      appendLine("5. BUILD & EXPORT APK")
      appendLine("  ./gradlew :app:assembleDebug")
      appendLine("  Tip: You can test shell scripts or inspect the generated APK directly in the VM Lab tab!")
    }.trim()
  }

  private fun generateShellSolution(prompt: String, ragDocs: List<KnowledgeChunk>): String {
    val lower = prompt.lowercase(Locale.US)
    return buildString {
      appendLine("Shell & Virtualization Assistant (100% Offline):")
      when {
        "proot" in lower || "ubuntu" in lower || "termux" in lower -> {
          appendLine("• Install Ubuntu inside Termux (no root):")
          appendLine("  pkg update -y && pkg install proot-distro -y && proot-distro install ubuntu")
          appendLine("  proot-distro login ubuntu")
        }
        "adb" in lower -> {
          appendLine("• Useful ADB commands (PC → Phone over USB/Wireless Debugging):")
          appendLine("  adb devices")
          appendLine("  adb install -r app-debug.apk")
          appendLine("  adb logcat -v time *:E")
        }
        else -> {
          appendLine("• Inside the built-in VM Lab Console, try:")
          appendLine("  ls -la | tree | dryrun | inspect /apps/file.apk | free -h | df -h | snapshot")
        }
      }
      if (ragDocs.isNotEmpty()) {
        appendLine()
        ragDocs.take(2).forEach { appendLine("• ${it.title}: ${it.body}") }
      }
    }.trim()
  }

  private fun adviseDeviceHealth(
    prompt: String,
    liveDeviceSummary: String?,
    ragDocs: List<KnowledgeChunk>,
  ): String = buildString {
    appendLine("On-Device Telemetry & Optimization Analysis:")
    if (!liveDeviceSummary.isNullOrBlank()) {
      appendLine("• Live Device Status: $liveDeviceSummary")
      appendLine()
    }
    if (ragDocs.isNotEmpty()) {
      ragDocs.take(3).forEach { doc ->
        appendLine("• ${doc.title}")
        appendLine("  ${doc.body}")
        appendLine()
      }
    } else {
      appendLine("• Use Care → Run Optimization for safe cache cleanup, or Gaming Mode for max supported Hz display refresh.")
    }
  }.trim()

  private fun generateMarkovAndRagSynthesis(prompt: String, ragDocs: List<KnowledgeChunk>): String {
    val seedTokens = tokenize(prompt).takeLast(2)
    val generated = sampleTrigramContinuation(seedTokens, maxWords = 48)
    return buildString {
      appendLine("Local Trigram Language Synthesis (trained on ${builtInChunks.size + userChunks.size} chunks, ${trigramModel.size} transition states):")
      appendLine()
      appendLine(generated)
      if (ragDocs.isNotEmpty()) {
        appendLine()
        appendLine("Grounded Reference Context (${ragDocs.first().title}):")
        appendLine(ragDocs.first().body)
      }
    }.trim()
  }

  private fun synthesizeHybridRagResponse(
    prompt: String,
    matches: List<Pair<KnowledgeChunk, Float>>,
    historyPairs: List<Pair<String, String>>,
    liveDeviceSummary: String?,
  ): String = buildString {
    val lower = prompt.lowercase(Locale.US).trim()
    val isGreeting = Regex("""^(hi|hello|hey|yo|sup|good morning|good evening|good afternoon)\b[!.? ]*$""")
      .matches(lower)

    if (isGreeting) {
      appendLine("Hello! I am DeviceGuard's offline neural engine running 100% on your device.")
      appendLine()
      appendLine("What I can help with right now:")
      appendLine("• Android rooting, bootloader unlocking, Magisk & Play Integrity")
      appendLine("• Building or debugging Android/Kotlin/Gradle projects & ZIP → APK workflows")
      appendLine("• Triaging Virus Lab reports, APK permissions & SHA-256 hashes")
      appendLine("• Math & base conversions (e.g. 3x + 5 = 20, factor 360, 0xFF)")
      appendLine("• Summarizing long text or learning your own notes via 'Train Brain'")
      return@buildString
    }

    if (matches.isNotEmpty()) {
      val best = matches.first().first
      appendLine(best.title)
      appendLine()
      appendLine(best.body)
      if (matches.size > 1) {
        appendLine()
        appendLine("Related Topics:")
        matches.drop(1).take(2).forEach { (chunk, _) ->
          appendLine("• ${chunk.title}: ${chunk.body.take(220)}")
        }
      }
    } else {
      appendLine("I searched ${builtInChunks.size + userChunks.size} local knowledge entries (${idfMap.size} terms) and did not find a high-confidence match for that exact question — so I won't guess or show unrelated results.")
      if (!liveDeviceSummary.isNullOrBlank() && Regex("""\b(my phone|device|status|ram|battery|storage|score|audit)\b""").containsMatchIn(lower)) {
        appendLine()
        appendLine("Live Device Snapshot: $liveDeviceSummary")
      }
      if (historyPairs.isNotEmpty()) {
        appendLine("Conversation turns in context: ${historyPairs.size}")
      }
      appendLine()
      appendLine("Try phrasing with keywords like 'root', 'bootloader', 'Play Integrity', 'microG', 'ZIP to APK', 'Gradle', 'permissions', or teach me custom notes using 'Train Brain' in the top bar.")
    }
  }.trim()

  private fun sampleTrigramContinuation(seed: List<String>, maxWords: Int): String {
    if (trigramModel.isEmpty()) return "Local trigram memory is empty."
    val rng = Random(System.currentTimeMillis())
    val fallbackKey = trigramModel.keys.random(rng)
    var w1 = seed.getOrNull(0) ?: fallbackKey.first
    var w2 = seed.getOrNull(1) ?: fallbackKey.second
    if (!trigramModel.containsKey(w1 to w2)) {
      val near = trigramModel.keys.firstOrNull { it.first == w1 || it.second == w2 } ?: fallbackKey
      w1 = near.first
      w2 = near.second
    }
    val words = mutableListOf(w1, w2)
    for (step in 0 until maxWords) {
      val dist = trigramModel[w1 to w2] ?: break
      val total = dist.values.sum().coerceAtLeast(1)
      var pick = rng.nextInt(total)
      var chosen = dist.keys.first()
      for ((tok, cnt) in dist) {
        pick -= cnt
        if (pick < 0) {
          chosen = tok
          break
        }
      }
      words.add(chosen)
      w1 = w2
      w2 = chosen
    }
    return words.joinToString(" ").replaceFirstChar { it.uppercase() } + "."
  }

  private fun buildChunk(id: String, domain: String, title: String, body: String, isUser: Boolean): KnowledgeChunk {
    val tokens = tokenize("$title $body")
    return KnowledgeChunk(
      id = id,
      domain = domain,
      title = title,
      body = body,
      isUserTrained = isUser,
      tokens = tokens,
      vector = embedTokens(tokens),
    )
  }

  private fun rebuildIndicesLocked() {
    val all = builtInChunks + userChunks
    val df = HashMap<String, Int>()
    trigramModel.clear()
    all.forEach { chunk ->
      chunk.tokens.distinct().forEach { tok -> df[tok] = (df[tok] ?: 0) + 1 }
      val rawWords = chunk.body.lowercase(Locale.US)
        .replace(Regex("[^a-z0-9_+.#/-]+"), " ")
        .split(' ')
        .filter { it.isNotBlank() }
      for (i in 0 until (rawWords.size - 2)) {
        val key = rawWords[i] to rawWords[i + 1]
        val next = rawWords[i + 2]
        val bucket = trigramModel.getOrPut(key) { HashMap() }
        bucket[next] = (bucket[next] ?: 0) + 1
      }
    }
    idfMap.clear()
    val totalDocs = all.size.toDouble().coerceAtLeast(1.0)
    df.forEach { (tok, count) ->
      idfMap[tok] = ln((totalDocs - count + 0.5) / (count + 0.5) + 1.0).toFloat()
    }
  }

  private fun tokenize(text: String): List<String> {
    val stopwords = setOf("the", "and", "for", "with", "that", "this", "from", "are", "was", "have", "your", "you", "can", "how", "what", "why", "into", "about")
    return text.lowercase(Locale.US)
      .split(Regex("[^a-z0-9_+.#-]+"))
      .filter { it.length >= 2 && it !in stopwords }
  }

  private fun embedTokens(tokens: List<String>): FloatArray {
    val vec = FloatArray(dims)
    tokens.forEach { tok ->
      val weight = idfMap[tok] ?: 1.2f
      val h1 = (tok.hashCode() and 0x7FFFFFFF) % dims
      val sign1 = if ((tok.hashCode() and 1) == 0) 1f else -1f
      vec[h1] += weight * sign1
      // Character trigram subword projection for typo resilience
      if (tok.length >= 3) {
        for (i in 0..(tok.length - 3)) {
          val tri = tok.substring(i, i + 3)
          val h2 = (tri.hashCode() and 0x7FFFFFFF) % dims
          val sign2 = if ((tri.hashCode() and 2) == 0) 0.45f else -0.45f
          vec[h2] += sign2
        }
      }
    }
    var norm = 0f
    for (v in vec) norm += v * v
    val inv = if (norm > 1e-8f) 1f / sqrt(norm) else 0f
    if (inv > 0f) {
      for (i in vec.indices) vec[i] *= inv
    }
    return vec
  }

  private fun cosine(a: FloatArray, b: FloatArray): Float {
    var dot = 0f
    for (i in a.indices) dot += a[i] * b[i]
    return dot.coerceIn(-1f, 1f)
  }

  private fun bm25Score(queryTokens: List<String>, doc: KnowledgeChunk): Float {
    if (queryTokens.isEmpty() || doc.tokens.isEmpty()) return 0f
    val tfMap = doc.tokens.groupingBy { it }.eachCount()
    val avgLen = 42.0
    val k1 = 1.4
    val b = 0.75
    var score = 0.0
    queryTokens.distinct().forEach { q ->
      val tf = tfMap[q] ?: 0
      if (tf > 0) {
        val idf = (idfMap[q] ?: 1.0f).toDouble()
        val denom = tf + k1 * (1.0 - b + b * (doc.tokens.size / avgLen))
        score += idf * (tf * (k1 + 1.0)) / denom
      }
    }
    return score.toFloat()
  }

  private fun loadUserChunksLocked(): List<KnowledgeChunk> {
    if (!customCorpusFile.exists()) return emptyList()
    return runCatching {
      val arr = JSONArray(customCorpusFile.readText(Charsets.UTF_8))
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          add(
            buildChunk(
              id = o.getString("id"),
              domain = "User Trained",
              title = o.getString("title"),
              body = o.getString("body"),
              isUser = true,
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun saveUserChunksLocked() {
    val arr = JSONArray()
    userChunks.forEach { c ->
      arr.put(
        JSONObject().apply {
          put("id", c.id)
          put("title", c.title)
          put("body", c.body)
        },
      )
    }
    customCorpusFile.writeText(arr.toString(2), Charsets.UTF_8)
  }

  private fun extractMathExpression(prompt: String): String? {
    val cleaned = prompt
      .replace("what is", "", ignoreCase = true)
      .replace("calculate", "", ignoreCase = true)
      .replace("compute", "", ignoreCase = true)
      .replace("eval", "", ignoreCase = true)
      .replace("?", "")
      .trim()
    if (cleaned.length < 3) return null
    val hasDigit = cleaned.any { it.isDigit() }
    val hasOp = cleaned.any { it in charArrayOf('+', '-', '*', '/', '^', '%') } ||
      Regex("""\b(sqrt|sin|cos|tan|log|ln|abs)\b""").containsMatchIn(cleaned.lowercase(Locale.US))
    return if (hasDigit && hasOp) cleaned else null
  }

  private fun primeFactors(nInput: Long): List<Long> {
    var n = nInput
    val res = mutableListOf<Long>()
    var d = 2L
    while (d * d <= n) {
      while (n % d == 0L) {
        res.add(d)
        n /= d
      }
      d += if (d == 2L) 1L else 2L
    }
    if (n > 1L) res.add(n)
    return res
  }

  private fun shannonEntropy(text: String): Double {
    if (text.isEmpty()) return 0.0
    val counts = text.groupingBy { it }.eachCount()
    val len = text.length.toDouble()
    var h = 0.0
    counts.values.forEach { c ->
      val p = c / len
      h -= p * (ln(p) / ln(2.0))
    }
    return h
  }

  private fun formatNumber(value: Double): String {
    val rounded = value.toLong()
    return if (abs(value - rounded) < 1e-9) rounded.toString()
    else String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
  }

  private class MathParser(private val raw: String) {
    private var pos = -1
    private var ch = 0

    private fun nextChar() {
      ch = if (++pos < raw.length) raw[pos].code else -1
    }

    private fun eat(charToEat: Int): Boolean {
      while (ch == ' '.code) nextChar()
      if (ch == charToEat) {
        nextChar()
        return true
      }
      return false
    }

    fun parse(): Double {
      nextChar()
      val x = parseExpression()
      while (ch == ' '.code) nextChar()
      if (pos < raw.length) throw IllegalArgumentException("Unexpected char: ${ch.toChar()}")
      return x
    }

    private fun parseExpression(): Double {
      var x = parseTerm()
      while (true) {
        when {
          eat('+'.code) -> x += parseTerm()
          eat('-'.code) -> x -= parseTerm()
          else -> return x
        }
      }
    }

    private fun parseTerm(): Double {
      var x = parsePower()
      while (true) {
        when {
          eat('*'.code) -> x *= parsePower()
          eat('/'.code) -> x /= parsePower()
          eat('%'.code) -> x %= parsePower()
          else -> return x
        }
      }
    }

    private fun parsePower(): Double {
      var x = parseFactor()
      if (eat('^'.code)) x = x.pow(parsePower())
      return x
    }

    private fun parseFactor(): Double {
      if (eat('+'.code)) return parseFactor()
      if (eat('-'.code)) return -parseFactor()
      var x: Double
      val startPos = pos
      if (eat('('.code)) {
        x = parseExpression()
        if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
      } else if (ch in '0'.code..'9'.code || ch == '.'.code) {
        while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
        x = raw.substring(startPos, pos).toDouble()
      } else if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) {
        while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) nextChar()
        val name = raw.substring(startPos, pos).lowercase(Locale.US)
        x = when (name) {
          "pi" -> PI
          "e" -> Math.E
          else -> {
            val arg = parseFactor()
            when (name) {
              "sqrt" -> sqrt(arg)
              "sin" -> sin(arg)
              "cos" -> cos(arg)
              "tan" -> tan(arg)
              "abs" -> abs(arg)
              "ln" -> ln(arg)
              "log" -> log10(arg)
              "exp" -> exp(arg)
              "acos" -> acos(arg)
              else -> throw IllegalArgumentException("Unknown function: $name")
            }
          }
        }
      } else {
        throw IllegalArgumentException("Unexpected char")
      }
      if (eat('!'.code)) {
        val n = x.toInt().coerceIn(0, 20)
        var f = 1.0
        for (i in 2..n) f *= i
        x = f
      }
      return x
    }
  }

  private object EnumMapCompat {
    fun scores(): MutableMap<ReasoningIntent, Float> = HashMap()
  }

  companion object {
    private val BuiltInKnowledgeSeed: List<Triple<String, String, String>> = listOf(
      Triple(
        "Security",
        "Android Privacy Hardening Checklist",
        "1. Disable 'Install unknown apps' for browsers after sideloading.\n2. Review Settings → Privacy → Permission manager for Camera, Mic, and Location.\n3. Audit Accessibility services and Device Admin apps regularly.\n4. Enable Private DNS (dns.quad9.net or dns.adguard-dns.com) for encrypted DNS.\n5. Keep Verified Boot locked and verify APK SHA-256 hashes before installing.",
      ),
      Triple(
        "Security",
        "Abused Android Permissions by Malware & Adware",
        "High-risk combinations include BIND_ACCESSIBILITY_SERVICE (reads screen content and performs fake taps), SYSTEM_ALERT_WINDOW (screen overlay phishing), READ_SMS / RECEIVE_SMS (stealing bank OTP codes), and REQUEST_INSTALL_PACKAGES (silent app droppers). Always check why an app needs these.",
      ),
      Triple(
        "Security",
        "EICAR Test Signature Explained",
        "The EICAR standard anti-virus test string is a harmless 68-byte ASCII signature created by security researchers solely to verify that scanners detect signatures properly. Finding EICAR in a test file means your scanner works — it is NOT real malware.",
      ),
      Triple(
        "Security",
        "Unknown User CA Certificates Risk",
        "Installing an untrusted User CA Certificate lets an attacker or proxy decrypt and inspect your HTTPS traffic (MitM). Check Settings → Security → Encryption & credentials → Trusted credentials → User tab and remove anything you did not intentionally install for development.",
      ),
      Triple(
        "Device Care",
        "Extend Android Battery Lifespan",
        "Keep daily charge between 20% and 80% when possible, avoid heavy gaming while fast charging above 40C, lower screen refresh rate from 120Hz to 60Hz when not gaming, and restrict background battery for apps you rarely open.",
      ),
      Triple(
        "microG",
        "microG-RE vs Full microG GmsCore",
        "microG-RE (app.revanced.android.gms) runs safely side-by-side with stock Google Play Services so ReVanced apps can sign in without replacing system Play Services. Full microG (com.google.android.gms) is only for de-Googled custom ROMs that support Signature Spoofing. Never install full microG over stock Play Services.",
      ),
      Triple(
        "Build & Gradle",
        "Fixing google-services.json Package Mismatches",
        "Error 'No matching client found for package name': open app/build.gradle.kts and match defaultConfig.applicationId to the package_name field inside app/google-services.json, or guard FirebaseApp.getApps(context) when building standalone open-source APKs without google-services.json.",
      ),
      Triple(
        "Build & Gradle",
        "GitHub Actions Debug APK Workflow Essentials",
        "Use actions/checkout@v4+, actions/setup-java@v5 (JDK 21), android-actions/setup-android@v3, install exact compileSdk platform (e.g. platforms;android-37.0), generate debug.keystore with keytool if absent, and run ./gradlew :app:assembleDebug.",
      ),
      Triple(
        "Virtualization",
        "Android Virtualization & Sandboxing Options",
        "1. Built-in GUI VM Lab: safe in-app Android/Linux/Windows sandboxed workspaces with ZIP snapshots and APK inspection.\n2. Shelter (Work Profile): native hardware-speed Android isolation without root.\n3. Termux + PRoot-Distro: real Ubuntu/Debian/Alpine Linux userland on Android.\n4. Android Linux Terminal (AVF): real KVM Debian VM on supported Android 15/16+ devices.",
      ),
      Triple(
        "Computer Science",
        "Algorithms, Big-O Complexity & Cryptography Basics",
        "Hash tables offer O(1) average lookup; binary search is O(log n); merge sort and quicksort average O(n log n). SHA-256 outputs a 256-bit cryptographic digest used to verify APK integrity without alteration.",
      ),
      Triple(
        "Rooting",
        "Why People Root Android & Key Trade-Offs",
        "People root Android for full backups (Neo Backup), system-wide ad blocking, custom kernels/ROMs, deeper privacy & firewall controls (AFWall+), and removing carrier bloatware. Trade-offs: unlocking the bootloader wipes user data, may void warranty, can trigger banking/Play Integrity checks, and increases risk if you grant root to untrusted apps.",
      ),
      Triple(
        "Rooting",
        "Safe Step-by-Step Bootloader Unlock & Magisk Rooting",
        "1. Back up all data (unlocking wipes the phone).\n2. Enable Developer Options → OEM Unlocking & USB Debugging.\n3. Reboot to bootloader: adb reboot bootloader.\n4. Unlock: fastboot flashing unlock (Pixel/modern) or follow OEM token process.\n5. Download the exact matching factory firmware for your build number and extract boot.img (or init_boot.img on Pixel 7+/Android 13+).\n6. Patch boot.img/init_boot.img inside official Magisk from GitHub.\n7. Flash via fastboot: fastboot flash boot magisk_patched.img (or fastboot flash init_boot magisk_patched.img) and reboot. Open the Root & Bootloader Guide on the Home or Fix tab for full OEM steps.",
      ),
      Triple(
        "Rooting",
        "Play Integrity, StrongBox/TEE & Unrooting Safely",
        "Unlocking the bootloader switches Android Verified Boot to orange/yellow state and breaks hardware-backed STRONG_INTEGRITY. Banking apps, Google Wallet, and some games may refuse to run. To restore stock integrity: uninstall Magisk (Restore Images), flash stock boot.img/init_boot.img (and full factory image), confirm the phone boots cleanly, then relock the bootloader with fastboot flashing lock (WARNING: only relock on 100% unmodified stock firmware or you risk a brick!).",
      ),
      Triple(
        "APK Lab",
        "Turning a Project ZIP into a Real APK",
        "DeviceGuard APK Lab gives you 3 real ways to convert ZIPs to APKs: (1) Extract bundled .apk files offline in one tap. (2) Compile raw Android/Flutter/React Native source ZIPs into real .apk artifacts directly via GitHub Actions in-app, then save, share, or scan them. (3) Copy the generated build-apk-local.sh script and run zip2apk inside a Termux/Linux VM environment.",
      ),
      Triple(
        "App Settings",
        "Full UI Density Scaling & Theme Studio",
        "To resize the entire interface (cards, buttons, icons, padding, and text — not just fonts), open Settings → Theme → Full UI Density & Scale. Pick Compact (85%), Standard (100%), Spacious (115%), or drag the slider from 75% to 130%. DeviceGuard updates Compose LocalDensity live and saves your choice automatically.",
      ),
      Triple(
        "Updates",
        "GitHub Self-Update & App Health Self-Check",
        "Open Settings → GitHub Self-Update to check your connected GitHub repository for newer release tags, read release notes, and download APK updates directly. Tap Self-Diagnosis to verify local Keystore, DataStore, network readiness, and storage health on-device.",
      ),
    )
  }
}
