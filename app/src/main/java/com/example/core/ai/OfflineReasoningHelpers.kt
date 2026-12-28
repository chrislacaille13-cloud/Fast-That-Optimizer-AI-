package com.example.core.ai

import java.util.Locale
import kotlin.math.pow

/**
 * Deterministic reasoning helpers for DeviceGuard's offline neural engine:
 * unit conversion, percentage/tip/interest math, structured writing/comparisons,
 * and multi-language code/error diagnostics.
 */
object OfflineReasoningHelpers {

  fun tryConvertUnits(prompt: String): String? {
    val clean = prompt.trim().lowercase(Locale.US)
    val match = Regex(
      """(?:convert\s+|what(?:'s| is)\s+)?(-?\d+(?:\.\d+)?)\s*(°?[a-z/]+)\s+(?:to|in|into)\s+(°?[a-z/]+)""",
    ).find(clean) ?: return null

    val value = match.groupValues[1].toDoubleOrNull() ?: return null
    val from = match.groupValues[2].trimStart('°')
    val to = match.groupValues[3].trimStart('°')

    val converted: Pair<Double, String>? = when {
      // Temperature
      from in setOf("c", "celsius") && to in setOf("f", "fahrenheit") -> (value * 9.0 / 5.0 + 32.0) to "°F"
      from in setOf("f", "fahrenheit") && to in setOf("c", "celsius") -> ((value - 32.0) * 5.0 / 9.0) to "°C"
      from in setOf("c", "celsius") && to in setOf("k", "kelvin") -> (value + 273.15) to "K"
      from in setOf("k", "kelvin") && to in setOf("c", "celsius") -> (value - 273.15) to "°C"
      from in setOf("f", "fahrenheit") && to in setOf("k", "kelvin") -> ((value - 32.0) * 5.0 / 9.0 + 273.15) to "K"
      from in setOf("k", "kelvin") && to in setOf("f", "fahrenheit") -> ((value - 273.15) * 9.0 / 5.0 + 32.0) to "°F"

      // Length
      else -> convertByFactor(value, from, to, LENGTH_METERS)
        ?: convertByFactor(value, from, to, MASS_GRAMS)
        ?: convertByFactor(value, from, to, DATA_BYTES)
        ?: convertByFactor(value, from, to, SPEED_MPS)
        ?: convertByFactor(value, from, to, TIME_SECONDS)
    }

    return converted?.let { (res, label) ->
      val formatted = formatSmart(res)
      "Unit Conversion\n\n${formatSmart(value)} ${match.groupValues[2]} = **$formatted $label**"
    }
  }

  fun tryPercentageOrFinance(prompt: String): String? {
    val lower = prompt.trim().lowercase(Locale.US)

    // "15% tip on 64.50"
    Regex("""(\d+(?:\.\d+)?)\s*%\s*tip\s*(?:on|of)\s*\$?(\d+(?:\.\d+)?)""").find(lower)?.let { m ->
      val pct = m.groupValues[1].toDoubleOrNull() ?: return@let
      val bill = m.groupValues[2].toDoubleOrNull() ?: return@let
      val tip = bill * (pct / 100.0)
      return "Tip Calculation\n\nBill: $${formatMoney(bill)}\nTip (${formatSmart(pct)}%): **$${formatMoney(tip)}**\nTotal: **$${formatMoney(bill + tip)}**"
    }

    // "20% of 150"
    Regex("""(\d+(?:\.\d+)?)\s*%\s*of\s*\$?(\d+(?:\.\d+)?)""").find(lower)?.let { m ->
      val pct = m.groupValues[1].toDoubleOrNull() ?: return@let
      val base = m.groupValues[2].toDoubleOrNull() ?: return@let
      val ans = base * (pct / 100.0)
      return "Percentage Calculation\n\n${formatSmart(pct)}% of ${formatSmart(base)} = **${formatSmart(ans)}**"
    }

    // "what percent is 45 of 60"
    Regex("""percent\s+is\s+(\d+(?:\.\d+)?)\s*(?:of|out of|/)\s*(\d+(?:\.\d+)?)""").find(lower)?.let { m ->
      val part = m.groupValues[1].toDoubleOrNull() ?: return@let
      val whole = m.groupValues[2].toDoubleOrNull()?.takeIf { it != 0.0 } ?: return@let
      return "Percentage Ratio\n\n${formatSmart(part)} out of ${formatSmart(whole)} = **${formatSmart((part / whole) * 100.0)}%**"
    }

    // "compound 1000 at 7% for 10 years"
    Regex("""compound\s+\$?(\d+(?:\.\d+)?)\s+at\s+(\d+(?:\.\d+)?)\s*%\s+for\s+(\d+(?:\.\d+)?)\s*years?""").find(lower)?.let { m ->
      val p = m.groupValues[1].toDoubleOrNull() ?: return@let
      val r = (m.groupValues[2].toDoubleOrNull() ?: return@let) / 100.0
      val t = m.groupValues[3].toDoubleOrNull() ?: return@let
      val total = p * (1.0 + r).pow(t)
      val gain = total - p
      return "Compound Growth (Annual)\n\nPrincipal: $${formatMoney(p)}\nRate: ${formatSmart(r * 100)}% for ${formatSmart(t)} yrs\nFinal Balance: **$${formatMoney(total)}**\nTotal Growth: **+$${formatMoney(gain)}**"
    }

    return null
  }

  fun tryStructuredWritingOrComparison(prompt: String): String? {
    val clean = prompt.trim()
    val lower = clean.lowercase(Locale.US)

    if (Regex("""^(write|draft)\s+(an?\s+)?(email|message|text)\b""").containsMatchIn(lower)) {
      val topic = clean.replace(Regex("""(?i)^(write|draft)\s+(an?\s+)?(email|message|text)\s*(about|to|for|regarding)?\s*"""), "")
        .trim()
        .ifBlank { "your topic" }
      return buildString {
        appendLine("Draft Template: ${topic.replaceFirstChar { it.uppercase() }}")
        appendLine()
        appendLine("Subject: Quick update regarding $topic")
        appendLine()
        appendLine("Hi [Name],")
        appendLine()
        appendLine("I'm reaching out about $topic. [Add 1-2 sentences with the key context or date.]")
        appendLine()
        appendLine("Could you please [state the single action you need] by [day/time]? Let me know if anything else is needed.")
        appendLine()
        appendLine("Thanks,")
        appendLine("[Your Name]")
      }.trim()
    }

    if (Regex("""^(make|create|build)\s+(a\s+)?checklist\b""").containsMatchIn(lower)) {
      val topic = clean.replace(Regex("""(?i)^(make|create|build)\s+(a\s+)?checklist\s*(for|to|of)?\s*"""), "")
        .trim()
        .ifBlank { "your goal" }
      return buildString {
        appendLine("Checklist: ${topic.replaceFirstChar { it.uppercase() }}")
        appendLine()
        appendLine("Preparation:")
        appendLine("☐ Define the exact goal & deadline for $topic")
        appendLine("☐ Gather required files, tools, or backups before starting")
        appendLine()
        appendLine("Execution:")
        appendLine("☐ Complete the highest-priority step first")
        appendLine("☐ Double-check errors, permissions, or edge cases")
        appendLine()
        appendLine("Verification:")
        appendLine("☐ Test the finished result end-to-end")
        appendLine("☐ Save a backup/copy once confirmed working")
      }.trim()
    }

    Regex("""(?i)(?:compare|difference between)\s+(.+?)\s+(?:vs\.?|and|or)\s+(.+?)[?.!]*$""").find(clean)?.let { m ->
      val a = m.groupValues[1].trim().take(36)
      val b = m.groupValues[2].trim().take(36)
      if (a.isNotBlank() && b.isNotBlank()) {
        return buildString {
          appendLine("Comparison Framework: $a vs $b")
          appendLine()
          appendLine("Evaluate both side-by-side on these 5 dimensions:")
          appendLine("• Speed & Performance — how fast is each for your main task?")
          appendLine("• Ease of Setup — which requires fewer steps or dependencies?")
          appendLine("• Security & Privacy — what data/permissions does each require?")
          appendLine("• Cost & Maintenance — free tier limits, battery/storage, updates?")
          appendLine("• Compatibility — does it work cleanly with your phone/project?")
          appendLine()
          appendLine("Tip: Ask specifically about well-known pairs like 'microG-RE vs full microG', 'Magisk vs KernelSU', 'VPN vs Private DNS', or 'Room vs DataStore' for a detailed local breakdown.")
        }.trim()
      }
    }

    return null
  }

  fun diagnoseCodeExtras(prompt: String): List<String> {
    val lower = prompt.lowercase(Locale.US)
    val tips = mutableListOf<String>()

    val lang = when {
      "fun " in prompt || "val " in prompt || "Composable" in prompt -> "Kotlin / Compose"
      "public class " in prompt || "System.out" in prompt -> "Java"
      "def " in prompt || "import " in prompt && ":" in prompt && "{" !in prompt -> "Python"
      "const " in prompt || "=>" in prompt || "function " in prompt -> "JavaScript / TypeScript"
      "SELECT " in prompt.uppercase(Locale.US) && "FROM " in prompt.uppercase(Locale.US) -> "SQL"
      "#!/usr/bin" in prompt || "pkg install" in lower -> "Bash / Termux Script"
      prompt.trim().startsWith("{") || prompt.trim().startsWith("[") -> "JSON"
      "<manifest" in lower || "<resources" in lower || "<LinearLayout" in prompt -> "Android XML"
      else -> null
    }
    if (lang != null) tips.add("Detected syntax: **$lang**")

    // Unbalanced delimiter check for code snippets
    if (prompt.length >= 16 && (prompt.contains("{") || prompt.contains("("))) {
      val braceDiff = prompt.count { it == '{' } - prompt.count { it == '}' }
      val parenDiff = prompt.count { it == '(' } - prompt.count { it == ')' }
      if (braceDiff != 0) tips.add("Syntax check: Unbalanced curly braces (`{` vs `}` diff = $braceDiff).")
      if (parenDiff != 0) tips.add("Syntax check: Unbalanced parentheses (`(` vs `)` diff = $parenDiff).")
    }

    when {
      "android.useandroidx" in lower ->
        tips.add("Fix: Add `android.useAndroidX=true` and `android.nonTransitiveRClass=true` to `gradle.properties` at the project root.")
      "no matching client found" in lower ->
        tips.add("Fix: Match `defaultConfig.applicationId` in `app/build.gradle.kts` to `package_name` inside `app/google-services.json` (or remove Firebase plugin if unused).")
      "networkonmainthreadexception" in lower ->
        tips.add("Fix: Move the HTTP/socket call inside `withContext(Dispatchers.IO) { ... }` (never call network I/O on the UI thread).")
      "nullpointerexception" in lower ->
        tips.add("Fix: Check the exact line in the stacktrace for `!!` or Java platform types; prefer safe calls (`?.`) and Elvis fallbacks (`?:`).")
      "outofmemoryerror" in lower ->
        tips.add("Fix: Downsample large bitmaps before decoding, stream large files in chunks instead of `readBytes()`, and raise `org.gradle.jvmargs=-Xmx2048m` for Gradle builds.")
      "http 401" in lower || "401 unauthorized" in lower ->
        tips.add("Fix (401): Your API key or GitHub token is missing, malformed, or expired — generate a fresh key and re-paste without extra spaces.")
      "http 403" in lower || "403 forbidden" in lower ->
        tips.add("Fix (403): Your token authenticated, but lacks required scopes (`repo` + `workflow` for GitHub APK Builder) or hit a permission/rate limit.")
      "#!/usr/bin/env" in lower && "command not found" in lower ->
        tips.add("Fix: You pasted a Termux/Linux shell script (`build-apk-local.sh`) into Android's built-in sandbox terminal. Run it in Termux/PRoot/Linux PC, or use APK Lab → Compile ZIP → APK on GitHub.")
      "class version" in lower || "unsupportedclassfilemajorversion" in lower || "jvm target" in lower ->
        tips.add("Fix: Align your JDK and Gradle versions — AGP 8.1-8.7 works cleanly with JDK 17; AGP 8.8+ supports JDK 17 or 21.")
      "unresolved reference" in lower ->
        tips.add("Fix: Check missing imports, verify the dependency is in `app/build.gradle.kts`, and confirm Compose/Material icons versions match your BOM.")
    }

    return tips
  }

  fun isFollowUpPrompt(prompt: String): Boolean {
    val lower = prompt.trim().lowercase(Locale.US)
    return Regex("""^(tell me more|more details?|explain simpler|eli5|simpler|why\??|how\??|steps\??|example\??|give an example|what next\??|continue|go deeper)[!.? ]*$""")
      .matches(lower)
  }

  private fun convertByFactor(
    value: Double,
    from: String,
    to: String,
    table: Map<String, Pair<Double, String>>,
  ): Pair<Double, String>? {
    val f = table[from] ?: return null
    val t = table[to] ?: return null
    val base = value * f.first
    return (base / t.first) to t.second
  }

  private fun formatSmart(value: Double): String {
    val absVal = kotlin.math.abs(value)
    return when {
      absVal == 0.0 -> "0"
      absVal >= 1000.0 -> String.format(Locale.US, "%,.2f", value).trimEnd('0').trimEnd('.')
      absVal >= 1.0 -> String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
      else -> String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
    }
  }

  private fun formatMoney(value: Double): String = String.format(Locale.US, "%,.2f", value)

  private val LENGTH_METERS = mapOf(
    "mm" to (0.001 to "mm"),
    "millimeter" to (0.001 to "mm"),
    "millimeters" to (0.001 to "mm"),
    "cm" to (0.01 to "cm"),
    "centimeter" to (0.01 to "cm"),
    "centimeters" to (0.01 to "cm"),
    "m" to (1.0 to "m"),
    "meter" to (1.0 to "m"),
    "meters" to (1.0 to "m"),
    "km" to (1000.0 to "km"),
    "kilometer" to (1000.0 to "km"),
    "kilometers" to (1000.0 to "km"),
    "in" to (0.0254 to "in"),
    "inch" to (0.0254 to "in"),
    "inches" to (0.0254 to "in"),
    "ft" to (0.3048 to "ft"),
    "foot" to (0.3048 to "ft"),
    "feet" to (0.3048 to "ft"),
    "yd" to (0.9144 to "yd"),
    "yard" to (0.9144 to "yd"),
    "yards" to (0.9144 to "yd"),
    "mi" to (1609.344 to "mi"),
    "mile" to (1609.344 to "mi"),
    "miles" to (1609.344 to "mi"),
  )

  private val MASS_GRAMS = mapOf(
    "mg" to (0.001 to "mg"),
    "g" to (1.0 to "g"),
    "gram" to (1.0 to "g"),
    "grams" to (1.0 to "g"),
    "kg" to (1000.0 to "kg"),
    "kilogram" to (1000.0 to "kg"),
    "kilograms" to (1000.0 to "kg"),
    "oz" to (28.349523 to "oz"),
    "ounce" to (28.349523 to "oz"),
    "ounces" to (28.349523 to "oz"),
    "lb" to (453.59237 to "lb"),
    "lbs" to (453.59237 to "lb"),
    "pound" to (453.59237 to "lb"),
    "pounds" to (453.59237 to "lb"),
  )

  private val DATA_BYTES = mapOf(
    "b" to (1.0 to "B"),
    "byte" to (1.0 to "B"),
    "bytes" to (1.0 to "B"),
    "kb" to (1024.0 to "KB"),
    "mb" to (1024.0 * 1024.0 to "MB"),
    "gb" to (1024.0 * 1024.0 * 1024.0 to "GB"),
    "tb" to (1024.0 * 1024.0 * 1024.0 * 1024.0 to "TB"),
  )

  private val SPEED_MPS = mapOf(
    "m/s" to (1.0 to "m/s"),
    "mps" to (1.0 to "m/s"),
    "km/h" to (1000.0 / 3600.0 to "km/h"),
    "kph" to (1000.0 / 3600.0 to "km/h"),
    "kmh" to (1000.0 / 3600.0 to "km/h"),
    "mph" to (1609.344 / 3600.0 to "mph"),
  )

  private val TIME_SECONDS = mapOf(
    "s" to (1.0 to "s"),
    "sec" to (1.0 to "s"),
    "second" to (1.0 to "s"),
    "seconds" to (1.0 to "s"),
    "min" to (60.0 to "min"),
    "mins" to (60.0 to "min"),
    "minute" to (60.0 to "min"),
    "minutes" to (60.0 to "min"),
    "hr" to (3600.0 to "hr"),
    "hrs" to (3600.0 to "hr"),
    "hour" to (3600.0 to "hr"),
    "hours" to (3600.0 to "hr"),
    "day" to (86400.0 to "days"),
    "days" to (86400.0 to "days"),
    "wk" to (604800.0 to "weeks"),
    "week" to (604800.0 to "weeks"),
    "weeks" to (604800.0 to "weeks"),
  )
}
