package com.example.core.ai

/**
 * Rich, curated offline knowledge corpus for DeviceGuard's local neural RAG engine.
 * Organized across domains so natural questions get sharp, accurate, zero-hallucination answers
 * without needing internet access.
 */
object OfflineKnowledgePack {
  val entries: List<Triple<String, String, String>> = listOf(
    // --- DeviceGuard & App Features ---
    Triple(
      "APK Lab",
      "Turning a Project ZIP into a Real APK",
      "DeviceGuard APK Lab gives you 3 real ways to turn a project ZIP into an APK:\n1. Extract bundled .apk files offline in one tap.\n2. Compile raw Android, Flutter, or React Native source ZIPs into real .apk artifacts via GitHub Actions right inside the app (then save, share, or scan them in Virus Lab).\n3. Copy build-apk-local.sh to run in Termux / PRoot Ubuntu / a Linux PC. Inside the built-in VM, run 'zip2apk' to audit ZIPs, extract bundled APKs, and generate build scripts.",
    ),
    Triple(
      "APK Lab",
      "Setting Up GitHub APK Builder (Free Token)",
      "Open APK Lab → ZIP → APK Lab and tap 'Get Free GitHub APK Builder Token' (or Setup Help). Sign in to GitHub, leave 'repo' and 'workflow' checked, tap 'Generate token', and copy the ghp_… key. Paste it into DeviceGuard (saved encrypted in Android Keystore), turn Offline Mode OFF, and tap 'Compile ZIP → APK on GitHub'. Your private repo is created automatically and a real debug .apk downloads in ~2–4 minutes.",
    ),
    Triple(
      "APK Lab",
      "Saved APK Build Projects & Sending to VM",
      "Every AI-generated Gradle project ZIP and any imported ZIP can be saved offline in APK Lab → Saved APK Build Projects. From there you can load it back into ZIP → APK with one tap, send it straight to the built-in VM /apps folder, save a copy, share, or delete it.",
    ),
    Triple(
      "APK Lab",
      "Why build-apk-local.sh Fails in the Built-In VM Terminal",
      "Android prevents sandboxed apps from bundling full JDK, Gradle, AAPT2, and D8 compilers locally. That is why build-apk-local.sh is meant for Termux / PRoot Ubuntu / a Linux PC (after 'pkg install -y openjdk-17 unzip wget gradle'). Inside the built-in VM, just type 'zip2apk' — or use GitHub Actions inside APK Lab to compile real APKs in the cloud.",
    ),
    Triple(
      "Online AI",
      "How to Get a Free Gemini API Key for Online AI",
      "Tap the 'Online AI' chip at the top of AI Studio → tap 'Get Free Key' (opens aistudio.google.com/apikey). Sign in with any Google account (no credit card needed for the free tier), click 'Create API key', copy the key starting with AIza…, paste it back into DeviceGuard, flip 'Enable Online AI Boost' ON, pick gemini-2.5-flash, and tap Save. Your key is stored only on your device.",
    ),
    Triple(
      "App Settings",
      "Full UI Density Scaling & Theme Studio",
      "To resize the entire interface (cards, buttons, icons, spacing, and text — not just fonts), open Settings → Theme → Full UI Density & Scale. Pick Compact (85%), Standard (100%), Spacious (115%), or drag the slider from 75% to 130%. DeviceGuard updates Compose LocalDensity live and saves your choice automatically.",
    ),
    Triple(
      "Updates",
      "GitHub Self-Update & App Health Self-Check",
      "Open Settings → GitHub Self-Update to check your connected GitHub repository for newer release tags, read release notes, and download APK updates directly. Tap Self-Diagnosis to verify local Keystore, DataStore, network readiness, and storage health on-device.",
    ),
    Triple(
      "App Settings",
      "Performance Mode, Fast Boost & Offline Mode",
      "Mode switches live cleanly in Settings → Performance & Network. Choose Eco Max (battery saver), Balanced, Turbo UI, or Esports Pro, run Fast Boost for quick tuning, or toggle Offline Mode to cut off all outbound networking across AI Studio, APK Lab, and Self-Update.",
    ),

    // --- Security, Privacy & Malware ---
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
      "Security",
      "VPN vs Private DNS vs Tor Explained",
      "Private DNS (DNS-over-TLS/HTTPS) encrypts domain lookups and can block trackers/ads with almost zero battery impact, but doesn't hide your IP address. A VPN encrypts all traffic and hides your IP from websites (shifts trust to the VPN provider). Tor routes traffic through 3 encrypted relays for strong anonymity at much slower speeds.",
    ),
    Triple(
      "Security",
      "Spotting Phishing & Social Engineering Attacks",
      "Watch for urgent threats ('account locked in 1 hour'), misspelled sender domains, shortened URLs, unexpected password-reset or MFA prompts, and requests for OTP codes or gift cards. Always open the official app/website directly instead of clicking links in texts or emails.",
    ),
    Triple(
      "Security",
      "Passkeys vs Passwords vs 2FA/TOTP",
      "Passkeys use public-key cryptography bound to your device biometrics — they are phishing-proof and cannot be leaked from a database breach. When passwords are still required, use a password manager (Bitwarden, KeePassDX) with unique 16+ char passwords and app-based TOTP 2FA instead of SMS codes.",
    ),
    Triple(
      "Security",
      "AES-256 vs RSA vs SHA-256 Hashing",
      "AES-256 is fast symmetric encryption (same key encrypts & decrypts, used for files/disks). RSA/ECC are asymmetric (public key encrypts/verifies, private key decrypts/signs). SHA-256 is a one-way cryptographic hash — you cannot reverse it, making it ideal for verifying APK downloads and passwords (with Argon2/bcrypt).",
    ),
    Triple(
      "Security",
      "APK Signing Schemes v1, v2, v3 & Verification",
      "v1 (JAR signing) hashes individual files inside META-INF. v2 hashes the entire APK binary block so even ZIP metadata tampering is detected. v3 adds key rotation support. Never install an unsigned or repacked APK whose SHA-256 or signing cert does not match the official developer release.",
    ),
    Triple(
      "Security",
      "Zip-Slip Vulnerability & Safe Extraction",
      "Zip-Slip happens when an archive contains filenames like '../../etc/file' that escape the target extraction directory. Always canonicalize each entry path and confirm it starts with the extraction directory's canonical path before writing bytes.",
    ),
    Triple(
      "Security",
      "Public Wi-Fi Safety & WPA3",
      "Prefer WPA3 or WPA2-AES home networks and avoid WPS. On public Wi-Fi, HTTPS protects most logins, Private DNS blocks DNS spoofing, and a trustworthy VPN prevents local traffic snooping. Never approve unknown Bluetooth pairing prompts.",
    ),

    // --- Rooting, Bootloaders & Custom ROMs ---
    Triple(
      "Rooting",
      "Why People Root Android & Key Trade-Offs",
      "People root Android for full app-data backups (Neo Backup), system-wide ad blocking, custom kernels/ROMs, deeper privacy & firewall rules (AFWall+), and removing carrier bloatware. Trade-offs: unlocking the bootloader wipes user data, may void warranty, can trigger banking/Play Integrity checks, and increases risk if you grant root to untrusted apps.",
    ),
    Triple(
      "Rooting",
      "Safe Step-by-Step Bootloader Unlock & Magisk Rooting",
      "1. Back up all data (unlocking wipes the phone).\n2. Enable Developer Options → OEM Unlocking & USB Debugging.\n3. Reboot to bootloader: adb reboot bootloader.\n4. Unlock: fastboot flashing unlock (Pixel/modern) or follow OEM unlock tool.\n5. Download exact matching stock firmware and extract boot.img (or init_boot.img on Pixel 7+/Android 13+).\n6. Patch the image inside official Magisk from GitHub.\n7. Flash via fastboot: fastboot flash boot magisk_patched.img (or init_boot) and reboot. Open the dedicated Root & Bootloader Guide page in DeviceGuard for full OEM steps.",
    ),
    Triple(
      "Rooting",
      "boot.img vs init_boot.img Explained",
      "On older devices (Android 12 and below), the ramdisk lives inside boot.img, so Magisk patches boot.img. On newer devices launching with Android 13+ (like Pixel 7/8/9), the ramdisk moved into init_boot.img — patch and flash init_boot.img instead.",
    ),
    Triple(
      "Rooting",
      "Magisk vs KernelSU vs APatch",
      "Magisk patches the boot/init_boot ramdisk and has the widest module ecosystem. KernelSU runs inside the Linux kernel itself (supported on GKI kernels like 5.10+/6.x) with strong per-app root isolation. APatch patches the kernel image directly using a SuperKey.",
    ),
    Triple(
      "Rooting",
      "OEM Bootloader Unlocking Differences",
      "Google Pixel: easiest official fastboot unlock (unlocked/non-Verizon units). Samsung: uses Download Mode + Odin; trips Knox permanently (breaks Samsung Pay/Secure Folder). OnePlus/Nothing: straightforward fastboot unlock. Xiaomi: requires Mi Unlock tool and waiting period. Motorola: requires free unlock code from Motorola's portal.",
    ),
    Triple(
      "Rooting",
      "Play Integrity, StrongBox/TEE & Unrooting Safely",
      "Unlocking the bootloader switches Android Verified Boot to orange/yellow state and breaks hardware-backed STRONG_INTEGRITY. Banking apps, Google Wallet, and some games may refuse to run. To restore stock: uninstall Magisk (Restore Images), flash exact stock factory firmware, confirm clean boot, then relock with 'fastboot flashing lock' (ONLY on 100% unmodified stock firmware or you risk a brick!).",
    ),
    Triple(
      "Rooting",
      "Custom ROMs: LineageOS, GrapheneOS & CalyxOS",
      "LineageOS extends older phones with clean, de-bloated Android updates. GrapheneOS (Pixel-only) hardens Android security and lets you run sandboxed Google Play as normal apps while relocking the bootloader. CalyxOS balances privacy with optional microG.",
    ),

    // --- Device Care & microG ---
    Triple(
      "Device Care",
      "Extend Android Battery Lifespan",
      "Keep daily charge between 20% and 80% when possible, avoid heavy gaming while fast charging above 40C, lower screen refresh rate from 120Hz to 60Hz when not gaming, and restrict background battery for apps you rarely open.",
    ),
    Triple(
      "Device Care",
      "Why Is My Android Phone Slow or Overheating?",
      "Check 4 things first: (1) Storage above 90% slows flash writes — free at least 10-15%. (2) Rogue background apps or heavy widgets draining CPU/RAM. (3) Gaming/charging in heat throttles CPU clocks above ~40C. (4) Restart once a week to clear stuck services and cached RAM.",
    ),
    Triple(
      "Device Care",
      "RAM Management on Android Explained",
      "On Linux/Android, unused RAM is wasted RAM — seeing 70-85% RAM used is healthy because Android keeps apps cached for instant launching and low battery drain. Only worry about RAM if apps constantly reload or the UI stutters.",
    ),
    Triple(
      "microG",
      "microG-RE vs Full microG GmsCore",
      "microG-RE (app.revanced.android.gms) runs safely side-by-side with stock Google Play Services so ReVanced apps can sign in without replacing system Play Services. Full microG (com.google.android.gms) is only for de-Googled custom ROMs that support Signature Spoofing. Never install full microG over stock Play Services.",
    ),

    // --- Android Development, Kotlin, Compose & Gradle ---
    Triple(
      "Build & Gradle",
      "Fixing google-services.json Package Mismatches",
      "Error 'No matching client found for package name': open app/build.gradle.kts and match defaultConfig.applicationId to the package_name field inside app/google-services.json, or guard FirebaseApp.getApps(context) when building standalone open-source APKs without google-services.json.",
    ),
    Triple(
      "Build & Gradle",
      "Fixing android.useAndroidX Property Error",
      "Error 'This project uses AndroidX dependencies, but the android.useAndroidX property is not enabled': add a gradle.properties file in the project root containing:\norg.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\nandroid.nonTransitiveRClass=true",
    ),
    Triple(
      "Build & Gradle",
      "GitHub Actions Debug APK Workflow Essentials",
      "Use actions/checkout@v4, actions/setup-java@v4 (JDK 17 for AGP 8.x, JDK 21 for AGP 8.9+), android-actions/setup-android@v3, gradle/actions/setup-gradle@v4 (specify gradle-version when gradlew is missing), ensure gradle.properties has android.useAndroidX=true, and run assembleDebug --no-daemon --stacktrace.",
    ),
    Triple(
      "Build & Gradle",
      "AGP, Gradle & JDK Compatibility Guide",
      "AGP 8.1-8.2 needs Gradle 8.0-8.2 + JDK 17. AGP 8.5-8.7 needs Gradle 8.7-8.9 + JDK 17. AGP 8.8+ / 9.x needs JDK 17 or 21. Always align Kotlin version with its matching Compose Compiler plugin (Kotlin 2.0+ uses org.jetbrains.kotlin.plugin.compose).",
    ),
    Triple(
      "Build & Gradle",
      "Debug vs Release APK Signing",
      "Debug APKs are automatically signed with a throwaway debug.keystore (password: android) and install easily for testing. Release APKs require your own private keystore (.jks) with keep-safe passwords — if you lose the release key, you can never push updates to the Play Store under the same app listing.",
    ),
    Triple(
      "Android Dev",
      "Kotlin Coroutines & StateFlow Essentials",
      "Use viewModelScope.launch for async work in ViewModels, withContext(Dispatchers.IO) for disk/network calls, and MutableStateFlow + asStateFlow() collected via collectAsStateWithLifecycle() in Jetpack Compose so UI updates safely pause in the background.",
    ),
    Triple(
      "Android Dev",
      "Jetpack Compose Performance & Recomposition Tips",
      "Keep state immutable, use remember/derivedStateOf for computed values, give LazyColumn items stable keys (key = { it.id }), avoid allocating heavy objects inside draw/onDraw, and hoist state out of reusable leaf composables.",
    ),
    Triple(
      "Android Dev",
      "Room vs DataStore vs SharedPreferences",
      "Use DataStore (Preferences or Proto) for small key-value settings (theme, toggles). Use Room (SQLite) for structured queryable local lists and history. Use Android Keystore / encrypted storage for sensitive tokens and keys.",
    ),
    Triple(
      "Android Dev",
      "R8 / ProGuard Minification & Missing Class Fixes",
      "When release builds crash with ClassNotFoundException or missing JSON fields, R8 likely stripped a reflected class. Add -keep rules in proguard-rules.pro for @Serializable/Gson models or use kotlinx.serialization which generates compile-time serializers safely.",
    ),
    Triple(
      "Android Dev",
      "Modern Android Photo Picker (Zero Storage Permission)",
      "Never request READ_EXTERNAL_STORAGE or READ_MEDIA_IMAGES just to let users pick a photo. Use ActivityResultContracts.PickVisualMedia() in Compose — it requires zero permissions and stays Google Play compliant.",
    ),

    // --- Linux, Termux, Windows, ADB & Git ---
    Triple(
      "Shell & ADB",
      "Essential ADB & Fastboot Commands",
      "adb devices (list connected phones)\nadb install app.apk (sideload APK)\nadb logcat *:E (show errors live)\nadb shell pm list packages -3 (user apps)\nadb reboot bootloader (enter fastboot)\nfastboot devices (verify bootloader connection)\nfastboot flash boot magisk_patched.img",
    ),
    Triple(
      "Shell & ADB",
      "Linux File Permissions (chmod & chown)",
      "r=4 (read), w=2 (write), x=1 (execute). Order is Owner/Group/Others:\nchmod 755 script.sh → owner rwx, others rx (executable).\nchmod 600 secret.key → only owner can read/write.\nchmod +x gradlew → make Gradle wrapper executable.\nchown user:group file → change ownership.",
    ),
    Triple(
      "Shell & ADB",
      "Building Android APKs in Termux (Local Phone Build)",
      "Install Termux from F-Droid/GitHub (Play Store build is outdated). Run:\npkg update && pkg install -y openjdk-17 unzip wget gradle\nthen run your saved build-apk-local.sh inside Termux or a PRoot Ubuntu distro (proot-distro install ubuntu).",
    ),
    Triple(
      "Shell & ADB",
      "Git Essentials: Branch, Commit, Push & Undo",
      "git status (check changes)\ngit add -A && git commit -m \"msg\" (save snapshot)\ngit checkout -b feat (new branch)\ngit pull --rebase (update cleanly)\ngit log --oneline -n 10 (recent history)\ngit restore file (discard unstaged edits)\ngit reset --soft HEAD~1 (undo last commit, keep changes)",
    ),
    Triple(
      "Shell & ADB",
      "Linux Networking Troubleshooting Commands",
      "ip addr (show IPs)\nping -c 4 1.1.1.1 (test raw connectivity)\ncurl -I https://example.com (check HTTP headers/status)\nss -tulnp (show open listening ports)\ndig example.com (DNS lookup)\nufw status (check firewall rules)",
    ),
    Triple(
      "Shell & ADB",
      "PowerShell & Windows Terminal Quick Equivalents",
      "ls/dir (list files) • Get-Content file (cat) • Select-String term file (grep) • Get-Process (ps) • Test-NetConnection host -Port 443 (check TCP port) • Get-FileHash file -Algorithm SHA256 (checksum) • winget install app (package manager).",
    ),
    Triple(
      "Virtualization",
      "Android Virtualization & Sandboxing Options",
      "1. Built-in GUI VM Lab: safe in-app Android/Linux/Windows sandboxed workspaces with ZIP snapshots and APK inspection.\n2. Shelter (Work Profile): native hardware-speed Android isolation without root.\n3. Termux + PRoot-Distro: real Ubuntu/Debian/Alpine Linux userland on Android.\n4. Android Linux Terminal (AVF): real KVM Debian VM on supported Android 15/16+ devices.",
    ),

    // --- Programming, Web, APIs & Computer Science ---
    Triple(
      "Programming",
      "HTTP Status Codes Cheat Sheet",
      "200 OK (success) • 201 Created • 204 No Content\n301/302 Redirect • 304 Not Modified\n400 Bad Request (invalid payload/JSON)\n401 Unauthorized (bad or missing API key/token)\n403 Forbidden (valid token, missing permission/scope)\n404 Not Found (wrong URL/repo/branch)\n429 Too Many Requests (rate limit — back off & retry)\n500/502/503 Server Error",
    ),
    Triple(
      "Programming",
      "Python Quick Reference & Best Practices",
      "Use virtual environments (python -m venv .venv), type hints (def add(a: int, b: int) -> int:), list comprehensions ([x*2 for x in nums if x > 0]), f-strings (f\"{name}: {score}\"), and 'with open(...) as f:' so files close cleanly.",
    ),
    Triple(
      "Programming",
      "JavaScript & TypeScript Core Concepts",
      "Prefer const over let (avoid var). Use async/await with try/catch for promises, strict equality (===), optional chaining (user?.name), and nullish coalescing (val ?? \"default\"). TypeScript catches shape bugs at compile time before runtime.",
    ),
    Triple(
      "Programming",
      "SQL Joins, Indexes & Parameterized Queries",
      "INNER JOIN returns matching rows from both tables; LEFT JOIN keeps all left rows + matching right rows. Add indexes to columns used heavily in WHERE/JOIN clauses. Always use parameterized queries (? or $1) instead of string concatenation to prevent SQL injection.",
    ),
    Triple(
      "Programming",
      "JSON vs YAML vs XML Formats",
      "JSON is strict, fast, and universal for REST APIs (no comments, double quotes required). YAML uses indentation and supports comments (great for GitHub Actions & Docker Compose — watch spaces vs tabs!). XML uses paired tags and namespaces (used by Android manifests & layouts).",
    ),
    Triple(
      "Programming",
      "Docker & Containers Explained Simply",
      "A container packages an app plus its exact libraries/runtime so it runs identically everywhere, sharing the host OS kernel (lighter & faster than full VMs). Dockerfile builds an immutable image; 'docker compose up' runs multi-service stacks together.",
    ),
    Triple(
      "Computer Science",
      "Algorithms, Big-O Complexity & Data Structures",
      "O(1): hash table lookup/array index.\nO(log n): binary search, balanced tree lookup.\nO(n): linear scan.\nO(n log n): merge sort, timsort, heapsort.\nO(n^2): nested loops, bubble sort.\nStack = LIFO (undo/backstack); Queue = FIFO (tasks/buffers).",
    ),
    Triple(
      "Computer Science",
      "How CPU, GPU, RAM, NPU & Storage Work Together",
      "CPU runs general OS & app logic sequentially/multi-core. GPU executes thousands of parallel math ops for 3D graphics & shaders. NPU accelerates AI matrix math with low power. RAM is fast temporary working memory (wiped on reboot). UFS/NVMe storage persists files long-term.",
    ),
    Triple(
      "Computer Science",
      "Regex (Regular Expressions) Cheat Sheet",
      ". any char • \\d digit • \\w word char • \\s whitespace\n+ one or more • * zero or more • ? optional\n^ start of line • $ end of line • [a-z] range\n(group) capture • | OR • \\. literal dot\nExample email-like check: ^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$",
    ),

    // --- Everyday Life, Learning, Writing & Finance ---
    Triple(
      "Productivity",
      "Debugging Mindset: Find Any Bug Faster",
      "1. Reproduce it reliably on the smallest input possible.\n2. Read the EXACT first error line in the log (not the final cascade).\n3. Isolate with binary search (comment out half / check git bisect).\n4. Verify assumptions (print actual values, types, URLs, permissions).\n5. Explain the code line-by-line out loud ('rubber duck debugging').",
    ),
    Triple(
      "Productivity",
      "Effective Learning: Active Recall & Spaced Repetition",
      "Re-reading notes feels productive but fades fast. Test yourself without looking (active recall), review right before you're about to forget (spaced repetition: 1d, 3d, 7d, 21d), and explain concepts in plain language as if teaching a beginner (Feynman technique).",
    ),
    Triple(
      "Productivity",
      "Writing Clear Emails & Messages",
      "Lead with the main ask in sentence 1. Use a specific subject line ('Action Needed: API Key Access by Friday'). Keep paragraphs 1-3 lines, use bullets for options/dates, and end with one clear next step.",
    ),
    Triple(
      "Science",
      "Metric & Everyday Measurement Quick Reference",
      "Length: 1 in = 2.54 cm | 1 ft = 30.48 cm | 1 mi = 1.609 km\nMass: 1 oz = 28.35 g | 1 lb = 0.4536 kg\nTemp: °F = (°C × 9/5) + 32 | °C = (°F − 32) × 5/9\nVolume: 1 gal (US) = 3.785 L | 1 cup = 236.6 mL\nYou can also ask me directly: 'convert 72 f to c' or 'convert 10 km to miles'!",
    ),
    Triple(
      "Science",
      "Sleep, Energy & Focus Fundamentals",
      "Aim for 7-9 hours of consistent sleep with a steady wake time. Morning sunlight sets circadian rhythm; stop caffeine 8-10 hours before bed. For deep focus, work in 25-50 minute phone-free blocks (Pomodoro) with 5-10 minute movement breaks and steady hydration.",
    ),
    Triple(
      "Finance",
      "50/30/20 Budget & Compound Interest Basics",
      "The 50/30/20 framework splits take-home income into 50% Needs (housing, food, utilities), 30% Wants, and 20% Savings/Debt payoff. Compound interest formula: A = P × (1 + r/n)^(n×t). Rule of 72: divide 72 by annual return % to estimate years to double (e.g., 72 / 8% ≈ 9 years).",
    ),
    Triple(
      "Wellness",
      "Troubleshooting Home Wi-Fi Dead Zones & Slow Speed",
      "1. Reboot modem/router (unplug 30 seconds).\n2. Compare speed near the router vs far away.\n3. Use 5 GHz / 6 GHz for speed near the router, 2.4 GHz for range through walls.\n4. Place router high, central, and away from metal/microwaves.\n5. Test Ethernet directly to isolate Wi-Fi vs ISP slowdowns.",
    ),
    Triple(
      "General",
      "How to Back Up Your Phone Safely (3-2-1 Rule)",
      "Keep 3 copies of important data, on 2 different types of media (e.g., phone + external drive), with 1 copy off-site (encrypted cloud). Test restoring a backup occasionally — an untested backup isn't a real backup. Use DeviceGuard's Backup tab for encrypted local ZIP backups.",
    ),
    Triple(
      "General",
      "Troubleshooting App Crashes & Freeze Loops on Android",
      "1. Force stop the app and reopen.\n2. Clear the app's Cache (keeps logins/data).\n3. Check Play Store / source for an updated version matching your Android API.\n4. Check free storage (>10% free).\n5. Avoid 'Clear Storage' unless you have a backup or don't mind signing back in.",
    ),
    Triple(
      "General",
      "Compare Free Cloud AI vs Local Offline AI",
      "Local Offline AI runs instantaneously with 100% privacy, zero internet, zero API keys, and zero rate limits — ideal for security audits, Gradle/root guidance, math, unit conversions, coding diagnostics, summarizing text, and notes you train. Online AI (optional free Gemini API key from aistudio.google.com/apikey) excels at open-ended creative writing, rare world facts, and custom multi-file app generation.",
    ),
    Triple(
      "General",
      "What Is DNS, DHCP & IP Address?",
      "IP address (e.g. 192.168.1.25) is your device's network address. DHCP automatically hands out IP addresses on Wi-Fi. DNS is the internet's phonebook, turning human names like github.com into numeric IP addresses.",
    ),
  )
}
