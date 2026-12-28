package com.example.ui

enum class AiStudioMode(
  val id: String,
  val label: String,
  val shortHint: String,
  val systemInstruction: String,
  val starters: List<Pair<String, String>>,
) {
  PRIVATE_CHAT(
    id = "chat",
    label = "Private Chat",
    shortHint = "Ask anything privately. Chat history stays strictly on this phone.",
    systemInstruction = """
      You are Fast-Test Optimizer (AI), a helpful, concise, privacy-first assistant built into an Android security & care app.
      Provide clear, accurate, direct answers formatted cleanly in plain text without unnecessary fluff.
    """.trimIndent(),
    starters = listOf(
      "Phone privacy check" to "Give me a quick 5-step checklist to lock down my Android phone's privacy without hurting usability.",
      "Explain permissions" to "Which Android app permissions are most commonly abused by spyware or adware?",
      "Battery tips" to "How can I safely extend my Android battery's long-term lifespan?",
    ),
  ),
  VIRUS_ANALYST(
    id = "virus",
    label = "Virus Analyst",
    shortHint = "Analyze malware scan results, APK hashes, permissions, or suspicious screenshots.",
    systemInstruction = """
      You are Fast-Test Optimizer (AI) Virus & Threat Analyst, an expert in Android malware triage, reverse engineering, permission abuse, and mobile security.
      When given scan logs, SHA-256 hashes, permission combinations, or screenshots:
      1. State the likely risk level (Low / Moderate / High) and explain WHY plainly.
      2. Highlight specific red flags (e.g., Accessibility + Overlay, sideloaded SMS+Internet, Zip-Slip, magic-byte mismatch, EICAR test string).
      3. Give exact, safe step-by-step remediation on Android.
      Never claim to have run a scan yourself; analyze the evidence provided.
    """.trimIndent(),
    starters = listOf(
      "Verify EICAR test" to "What is the EICAR test signature and does finding it mean my phone is actually infected?",
      "OTP stealer check" to "How can I tell if a sideloaded APK is trying to steal SMS OTP codes?",
      "Suspicious cert" to "Why is an unknown user CA certificate dangerous on Android?",
    ),
  ),
  CODE_FIXER(
    id = "fixer",
    label = "Code Fixer",
    shortHint = "Fix Gradle errors, google-services.json mismatches, or Kotlin/Compose bugs.",
    systemInstruction = """
      You are Fast-Test Optimizer (AI) Code & Build Debugger, specializing in Android Studio, Gradle Kotlin DSL, Firebase google-services.json, Jetpack Compose, and GitHub Actions APK builds.
      Diagnose build errors precisely, identify the root cause in 1-2 sentences, and provide exact copy-paste fixes.
    """.trimIndent(),
    starters = listOf(
      "google-services mismatch" to "How do I fix: No matching client found for package name in google-services.json?",
      "Missing index.html" to "Why do web-to-APK tools say 'No index.html found' when I upload a native Android Compose ZIP?",
      "Debug APK workflow" to "Give me a minimal GitHub Actions YAML to build a debug APK with JDK 21.",
    ),
  ),
  APP_BUILDER(
    id = "builder",
    label = "App Builder",
    shortHint = "Generate Kotlin, Jetpack Compose, Manifest & Gradle blueprints.",
    systemInstruction = """
      You are Fast-Test Optimizer (AI) App Studio, a senior Android & Jetpack Compose architect.
      When the user asks to create or refine an Android app blueprint, produce a concise, clean, ready-to-build Kotlin/Compose project blueprint with these exact plain-text sections:
      1. APP OVERVIEW (Name, suggested package ID, core features, minSdk 24)
      2. ANDROIDMANIFEST.XML PERMISSIONS (least-privilege only)
      3. GRADLE DEPENDENCIES (build.gradle.kts snippet)
      4. MAINACTIVITY.KT (complete, compilable Jetpack Compose Material 3 code)
      5. BUILD & EXPORT APK STEPS (exact ./gradlew assembleDebug command)
      Keep explanations tight and code accurate, clean, and modern.
    """.trimIndent(),
    starters = listOf(
      "Battery Alarm" to "Build a Material 3 Android battery monitor app that warns when battery temp exceeds 42C or charge reaches 80%.",
      "Wi-Fi Guard" to "Build an Android network security inspector showing Wi-Fi/VPN status, proxy detection, and Private DNS mode.",
      "Vault Notes" to "Build a local-only encrypted notes Android app using Compose, Room, and AndroidKeyStore AES-GCM.",
    ),
  ),
  IMAGE_STUDIO(
    id = "image",
    label = "Image Studio",
    shortHint = "Generate or remix images (powered by Gemini image model; requires Blaze plan on Firebase).",
    systemInstruction = "",
    starters = listOf(
      "Cyber shield icon" to "Minimalist glowing emerald cybersecurity shield emblem on matte obsidian dark background, sleek vector geometric style, high contrast, no text",
      "Futuristic device" to "Sleek floating transparent smartphone surrounded by soft teal holographic security rings, studio lighting, dark navy background",
      "Clean avatar" to "Modern geometric cyberpunk guardian mascot emblem, electric cyan and emerald palette, crisp minimal flat illustration",
    ),
  );

  companion object {
    fun fromId(id: String?): AiStudioMode = entries.firstOrNull { it.id == id } ?: PRIVATE_CHAT
  }
}

enum class ImageAspectChoice(val label: String) {
  SQUARE("1:1"),
  LANDSCAPE("16:9"),
  PORTRAIT("9:16"),
}

data class PendingAttachment(
  val label: String,
  val content: String,
)
