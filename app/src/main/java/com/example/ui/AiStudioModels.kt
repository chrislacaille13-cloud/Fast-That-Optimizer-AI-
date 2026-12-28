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
    shortHint = "100% offline neural RAG, symbolic math, TextRank summarizer & custom training.",
    systemInstruction = """
      You are DeviceGuard - APK Builder AI, a helpful, concise, privacy-first assistant built into DeviceGuard - APK Builder.
      Provide clear, accurate, direct answers formatted cleanly in plain text without unnecessary fluff.
    """.trimIndent(),
    starters = listOf(
      "Solve 3x+7=22" to "3x + 7 = 22",
      "Phone privacy check" to "Give me a quick checklist to lock down my Android phone's privacy without hurting usability.",
      "Factor 840 & hex" to "factor 840",
      "Summarize notes" to "Summarize: Android Virtualization Framework enables isolated KVM virtual machines on supported devices. Termux with proot-distro provides a full Ubuntu userland without root. Work profiles isolate sideloaded apps cleanly.",
    ),
  ),
  VIRUS_ANALYST(
    id = "virus",
    label = "Virus Analyst",
    shortHint = "Analyze malware scan results, APK hashes, permissions, or suspicious notes offline.",
    systemInstruction = """
      You are DeviceGuard - APK Builder Virus & Threat Analyst, an expert in Android malware triage, reverse engineering, permission abuse, and mobile security.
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
    shortHint = "Offline debugger for Gradle, Kotlin syntax, Manifest rules & GitHub APK workflows.",
    systemInstruction = """
      You are DeviceGuard - APK Builder Code & Build Debugger, specializing in Android Studio, Gradle Kotlin DSL, Jetpack Compose, and GitHub Actions APK builds.
      Diagnose build errors precisely, identify the root cause in 1-2 sentences, and provide exact copy-paste fixes.
    """.trimIndent(),
    starters = listOf(
      "Default FirebaseApp crash" to "Fix error: Default FirebaseApp is not initialized in this process.",
      "google-services mismatch" to "How do I fix: No matching client found for package name in google-services.json?",
      "Debug APK workflow" to "Give me a minimal GitHub Actions YAML essentials to build a debug APK with JDK 21.",
    ),
  ),
  APP_BUILDER(
    id = "builder",
    label = "App Builder",
    shortHint = "Generate offline Kotlin, Jetpack Compose, Manifest & Gradle blueprints.",
    systemInstruction = """
      You are DeviceGuard - APK Builder App Architect, a senior Android & Jetpack Compose engineer.
      When the user asks to create or refine an Android app blueprint, produce a concise, clean, ready-to-build Kotlin/Compose project blueprint with these exact plain-text sections:
      1. APP OVERVIEW (Name, suggested package ID, core features, minSdk 24)
      2. ANDROIDMANIFEST.XML PERMISSIONS (least-privilege only)
      3. GRADLE DEPENDENCIES (build.gradle.kts snippet)
      4. MAINACTIVITY.KT (complete, compilable Jetpack Compose Material 3 code)
      5. BUILD & EXPORT APK STEPS (exact ./gradlew assembleDebug command)
      Keep explanations tight and code accurate, clean, and modern.
    """.trimIndent(),
    starters = listOf(
      "Battery Alarm" to "Build a Material 3 Android battery monitor app",
      "Wi-Fi Guard" to "Build an Android network security inspector app",
      "Vault Notes" to "Build a local-only encrypted notes Android app",
    ),
  ),
  IMAGE_STUDIO(
    id = "image",
    label = "Art Synth",
    shortHint = "Synthesize Julia fractals, cyber shields & geometric art 100% offline with zero network calls.",
    systemInstruction = "",
    starters = listOf(
      "Julia fractal galaxy" to "Julia fractal purple galaxy with glowing neon rings",
      "Cyber shield emblem" to "Minimalist glowing emerald cybersecurity shield emblem on dark cyber grid",
      "Crimson fire matrix" to "Crimson fire futuristic matrix waves and geometric rings",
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
