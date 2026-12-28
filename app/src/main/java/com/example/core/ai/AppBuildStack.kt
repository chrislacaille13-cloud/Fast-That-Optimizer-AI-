package com.example.core.ai

enum class AppBuildStack(
  val id: String,
  val label: String,
  val shortLabel: String,
  val badge: String,
  val description: String,
  val isInAppCompatible: Boolean,
) {
  WEB_IN_APP(
    id = "web_pwa",
    label = "In-App Web / PWA",
    shortLabel = "Web (In-App)",
    badge = "Default • Runs In-App",
    description = "HTML/CSS/JS app that runs live right inside DeviceGuard — no Gradle, JDK, or cloud needed.",
    isInAppCompatible = true,
  ),
  GRADLE_COMPOSE(
    id = "gradle_compose",
    label = "Android Gradle (Compose)",
    shortLabel = "Gradle",
    badge = "GitHub / Termux",
    description = "Native Kotlin + Jetpack Compose project. Needs GitHub Cloud Compiler or Termux/Android Studio for .apk.",
    isInAppCompatible = false,
  ),
  FLUTTER(
    id = "flutter",
    label = "Flutter (Dart)",
    shortLabel = "Flutter",
    badge = "GitHub / PC",
    description = "Cross-platform Dart Material 3 project with pubspec.yaml and GitHub APK workflow.",
    isInAppCompatible = false,
  ),
  REACT_NATIVE(
    id = "react_native",
    label = "React Native (Expo)",
    shortLabel = "React Native",
    badge = "GitHub / PC",
    description = "JavaScript + Expo mobile project with package.json, App.js, and GitHub workflow.",
    isInAppCompatible = false,
  );

  companion object {
    fun fromId(id: String?): AppBuildStack =
      entries.firstOrNull { it.id == id } ?: GRADLE_COMPOSE
  }
}

object AppStackGenerators {

  fun populateWebPwaProject(
    files: LinkedHashMap<String, String>,
    appName: String,
    promptSummary: String,
    accentHex: String,
    templateKey: String,
  ) {
    val safeName = appName.replace("<", "").replace(">", "").replace("\"", "'")
    val safePrompt = promptSummary.replace("<", "").replace(">", "").replace("\"", "'")
    val widgetMarkup = when (templateKey) {
      "NOTES_VAULT" -> """
        <section class="card">
          <h2>Quick Encrypted-Style Notes (Local Storage)</h2>
          <textarea id="noteInput" rows="3" placeholder="Type a private note..."></textarea>
          <button id="saveNoteBtn">Save Note</button>
          <ul id="noteList" class="list"></ul>
        </section>
      """.trimIndent()
      "EXPENSE_TRACKER" -> """
        <section class="card">
          <h2>Expense Tracker</h2>
          <div class="row">
            <input id="expLabel" type="text" placeholder="Item (e.g. Coffee)" />
            <input id="expAmt" type="number" step="0.01" placeholder="Amount" />
          </div>
          <button id="addExpBtn">Add Expense</button>
          <p class="metric">Total: <strong id="expTotal">$0.00</strong></p>
          <ul id="expList" class="list"></ul>
        </section>
      """.trimIndent()
      "HABIT_TIMER" -> """
        <section class="card">
          <h2>Focus & Habit Timer</h2>
          <p class="timer" id="timerDisplay">25:00</p>
          <div class="row">
            <button id="startTimerBtn">Start</button>
            <button id="resetTimerBtn" class="ghost">Reset</button>
          </div>
          <p class="muted" id="streakText">Completed sessions: 0</p>
        </section>
      """.trimIndent()
      else -> """
        <section class="card">
          <h2>Interactive Task & Item List</h2>
          <p class="muted">$safePrompt</p>
          <div class="row">
            <input id="itemInput" type="text" placeholder="Add item or task..." />
            <button id="addItemBtn">Add</button>
          </div>
          <ul id="itemList" class="list"></ul>
        </section>
      """.trimIndent()
    }

    val widgetScript = when (templateKey) {
      "NOTES_VAULT" -> """
        const KEY = 'dg_notes_v1';
        const input = document.getElementById('noteInput');
        const list = document.getElementById('noteList');
        const load = () => JSON.parse(localStorage.getItem(KEY) || '[]');
        const save = (arr) => localStorage.setItem(KEY, JSON.stringify(arr));
        function render() {
          const items = load();
          list.innerHTML = items.map((t, i) => '<li><span>' + esc(t) + '</span><button class="del" onclick="del(' + i + ')">✕</button></li>').join('') || '<li class="muted">No notes yet.</li>';
        }
        window.del = (i) => { const a = load(); a.splice(i, 1); save(a); render(); };
        document.getElementById('saveNoteBtn').onclick = () => {
          const v = input.value.trim(); if (!v) return;
          const a = load(); a.unshift(v); save(a); input.value = ''; render();
        };
        render();
      """.trimIndent()
      "EXPENSE_TRACKER" -> """
        const KEY = 'dg_expenses_v1';
        const lbl = document.getElementById('expLabel');
        const amt = document.getElementById('expAmt');
        const totalEl = document.getElementById('expTotal');
        const list = document.getElementById('expList');
        const load = () => JSON.parse(localStorage.getItem(KEY) || '[]');
        const save = (arr) => localStorage.setItem(KEY, JSON.stringify(arr));
        function render() {
          const items = load();
          const sum = items.reduce((s, x) => s + Number(x.amount || 0), 0);
          totalEl.textContent = '$' + sum.toFixed(2);
          list.innerHTML = items.map((x, i) => '<li><span>' + esc(x.label) + ' — $' + Number(x.amount).toFixed(2) + '</span><button class="del" onclick="del(' + i + ')">✕</button></li>').join('') || '<li class="muted">No expenses yet.</li>';
        }
        window.del = (i) => { const a = load(); a.splice(i, 1); save(a); render(); };
        document.getElementById('addExpBtn').onclick = () => {
          const l = lbl.value.trim(); const v = parseFloat(amt.value);
          if (!l || isNaN(v)) return;
          const a = load(); a.unshift({ label: l, amount: v }); save(a);
          lbl.value = ''; amt.value = ''; render();
        };
        render();
      """.trimIndent()
      "HABIT_TIMER" -> """
        let secs = 1500, running = false, iv = null;
        let done = Number(localStorage.getItem('dg_sessions_v1') || '0');
        const disp = document.getElementById('timerDisplay');
        const streak = document.getElementById('streakText');
        const startBtn = document.getElementById('startTimerBtn');
        function draw() {
          const m = String(Math.floor(secs / 60)).padStart(2, '0');
          const s = String(secs % 60).padStart(2, '0');
          disp.textContent = m + ':' + s;
          streak.textContent = 'Completed sessions: ' + done;
        }
        startBtn.onclick = () => {
          if (running) { clearInterval(iv); running = false; startBtn.textContent = 'Start'; return; }
          running = true; startBtn.textContent = 'Pause';
          iv = setInterval(() => {
            if (secs > 0) { secs--; draw(); }
            else { clearInterval(iv); running = false; done++; localStorage.setItem('dg_sessions_v1', String(done)); secs = 1500; startBtn.textContent = 'Start'; draw(); }
          }, 1000);
        };
        document.getElementById('resetTimerBtn').onclick = () => { clearInterval(iv); running = false; secs = 1500; startBtn.textContent = 'Start'; draw(); };
        draw();
      """.trimIndent()
      else -> """
        const KEY = 'dg_items_v1';
        const input = document.getElementById('itemInput');
        const list = document.getElementById('itemList');
        const load = () => JSON.parse(localStorage.getItem(KEY) || '[]');
        const save = (arr) => localStorage.setItem(KEY, JSON.stringify(arr));
        function render() {
          const items = load();
          list.innerHTML = items.map((t, i) => '<li><span>' + esc(t) + '</span><button class="del" onclick="del(' + i + ')">✕</button></li>').join('') || '<li class="muted">Add your first item above.</li>';
        }
        window.del = (i) => { const a = load(); a.splice(i, 1); save(a); render(); };
        document.getElementById('addItemBtn').onclick = () => {
          const v = input.value.trim(); if (!v) return;
          const a = load(); a.unshift(v); save(a); input.value = ''; render();
        };
        render();
      """.trimIndent()
    }

    val css = """
      :root { --accent: $accentHex; --bg: #0b1120; --card: #151e31; --text: #f1f5f9; --muted: #94a3b8; }
      * { box-sizing: border-box; font-family: system-ui, -apple-system, sans-serif; }
      body { margin: 0; padding: 16px; background: var(--bg); color: var(--text); }
      .wrap { max-width: 560px; margin: 0 auto; display: flex; flex-direction: column; gap: 14px; }
      header { display: flex; align-items: center; justify-content: space-between; padding: 6px 2px; }
      h1 { margin: 0; font-size: 1.35rem; }
      h2 { margin: 0 0 8px; font-size: 1.05rem; }
      .badge { background: rgba(56,189,248,0.16); color: var(--accent); padding: 4px 10px; border-radius: 999px; font-size: 0.72rem; font-weight: 700; }
      .card { background: var(--card); border: 1px solid rgba(148,163,184,0.2); border-radius: 16px; padding: 16px; display: flex; flex-direction: column; gap: 10px; }
      input, textarea { width: 100%; background: #0f172a; color: var(--text); border: 1px solid #334155; border-radius: 10px; padding: 10px 12px; font-size: 0.95rem; }
      button { background: var(--accent); color: #06131f; border: none; border-radius: 10px; padding: 10px 14px; font-weight: 700; cursor: pointer; font-size: 0.9rem; }
      button.ghost { background: transparent; color: var(--text); border: 1px solid #475569; }
      button.del { background: transparent; color: #f87171; padding: 4px 8px; }
      .row { display: flex; gap: 8px; align-items: center; }
      .list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 6px; }
      .list li { background: #0f172a; padding: 10px 12px; border-radius: 10px; display: flex; justify-content: space-between; align-items: center; gap: 8px; }
      .metric { margin: 0; font-size: 1.1rem; }
      .timer { margin: 8px 0; font-size: 2.6rem; font-weight: 800; text-align: center; letter-spacing: 0.04em; }
      .muted { color: var(--muted); font-size: 0.85rem; margin: 0; }
    """.trimIndent()

    val js = """
      function esc(s) { return String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;'); }
      $widgetScript
    """.trimIndent()

    val html = """
      <!doctype html>
      <html lang="en">
      <head>
        <meta charset="utf-8" />
        <meta name="viewport" content="width=device-width,initial-scale=1" />
        <title>$safeName</title>
        <link rel="manifest" href="manifest.json" />
        <link rel="stylesheet" href="styles.css" />
      </head>
      <body>
        <main class="wrap">
          <header>
            <h1>$safeName</h1>
            <span class="badge">In-App Web / PWA</span>
          </header>
          $widgetMarkup
          <p class="muted">100% offline • Stored locally in browser/WebView storage • Zero Gradle needed.</p>
        </main>
        <script src="app.js"></script>
      </body>
      </html>
    """.trimIndent()

    // Also include a self-contained single-file preview bundle so Android WebView can run it cleanly without file:// reads!
    files["index.html"] = html
    files["styles.css"] = css
    files["app.js"] = js
    files["manifest.json"] = """
      {
        "name": "$safeName",
        "short_name": "${safeName.take(12)}",
        "start_url": "index.html",
        "display": "standalone",
        "background_color": "#0b1120",
        "theme_color": "$accentHex"
      }
    """.trimIndent()
    files["README.md"] = """
      # $safeName (In-App Web / PWA)

      Built with DeviceGuard - APK Builder (100% offline, zero Gradle required).

      ## Run Immediately
      - Tap **Run In-App** directly inside DeviceGuard AI Studio!
      - Or open `index.html` in any browser (Chrome/Firefox/Safari) and choose "Add to Home Screen" to install as a PWA.

      ## Optional: Wrap as Native Android APK
      On a PC with Node.js + Java 17 + Android SDK, you can wrap this web app using Capacitor:
      `npm init -y && npm i @capacitor/core @capacitor/cli @capacitor/android && npx cap init "$safeName" com.example.webapp --web-dir . && npx cap add android && npx cap open android`
    """.trimIndent()
    // Inline single-file copy for instant zero-I/O preview inside DeviceGuard WebView
    files["preview_bundle.html"] = html
      .replace("<link rel=\"stylesheet\" href=\"styles.css\" />", "<style>\n$css\n</style>")
      .replace("<script src=\"app.js\"></script>", "<script>\n$js\n</script>")
  }

  fun populateFlutterProject(
    files: LinkedHashMap<String, String>,
    appName: String,
    slugName: String,
    promptSummary: String,
  ) {
    val safeSlug = slugName.lowercase().replace(Regex("[^a-z0-9_]"), "_").trim('_').ifBlank { "guard_flutter_app" }
    val safeName = appName.replace("'", "\\'")
    val safePrompt = promptSummary.replace("'", "\\'")
    files["pubspec.yaml"] = """
      name: $safeSlug
      description: "$safePrompt"
      publish_to: 'none'
      version: 1.0.0+1

      environment:
        sdk: '>=3.3.0 <4.0.0'

      dependencies:
        flutter:
          sdk: flutter

      dev_dependencies:
        flutter_test:
          sdk: flutter
        flutter_lints: ^4.0.0

      flutter:
        uses-material-design: true
    """.trimIndent()

    files["lib/main.dart"] = """
      import 'package:flutter/material.dart';

      void main() => runApp(const GeneratedApp());

      class GeneratedApp extends StatelessWidget {
        const GeneratedApp({super.key});

        @override
        Widget build(BuildContext context) {
          return MaterialApp(
            title: '$safeName',
            theme: ThemeData(colorSchemeSeed: Colors.indigo, useMaterial3: true),
            home: const HomePage(),
          );
        }
      }

      class HomePage extends StatefulWidget {
        const HomePage({super.key});

        @override
        State<HomePage> createState() => _HomePageState();
      }

      class _HomePageState extends State<HomePage> {
        final List<String> _items = [];
        final TextEditingController _ctrl = TextEditingController();

        @override
        Widget build(BuildContext context) {
          return Scaffold(
            appBar: AppBar(title: const Text('$safeName')),
            body: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Text('$safePrompt'),
                  const SizedBox(height: 12),
                  Row(
                    children: [
                      Expanded(
                        child: TextField(
                          controller: _ctrl,
                          decoration: const InputDecoration(
                            labelText: 'Add item',
                            border: OutlineInputBorder(),
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      FilledButton(
                        onPressed: () {
                          final v = _ctrl.text.trim();
                          if (v.isEmpty) return;
                          setState(() {
                            _items.insert(0, v);
                            _ctrl.clear();
                          });
                        },
                        child: const Text('Add'),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  Expanded(
                    child: ListView.builder(
                      itemCount: _items.length,
                      itemBuilder: (_, i) => Card(
                        child: ListTile(
                          title: Text(_items[i]),
                          trailing: IconButton(
                            icon: const Icon(Icons.delete_outline),
                            onPressed: () => setState(() => _items.removeAt(i)),
                          ),
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          );
        }
      }
    """.trimIndent()

    files[".github/workflows/build-apk.yml"] = """
      name: Build Flutter Debug APK
      on: [workflow_dispatch, push]
      jobs:
        build:
          runs-on: ubuntu-latest
          steps:
            - uses: actions/checkout@v4
            - uses: actions/setup-java@v4
              with:
                distribution: temurin
                java-version: '17'
            - uses: subosito/flutter-action@v2
              with:
                channel: stable
            - run: flutter create . --platforms=android --project-name $safeSlug
            - run: flutter pub get
            - run: flutter build apk --debug
            - uses: actions/upload-artifact@v4
              with:
                name: flutter-debug-apk
                path: build/app/outputs/flutter-apk/*.apk
    """.trimIndent()

    files["README.md"] = """
      # $appName (Flutter)
      Generated by DeviceGuard - APK Builder.
      Send this ZIP to APK Lab → Compile ZIP → APK on GitHub, or run `flutter create . --platforms=android && flutter build apk --debug` on a PC with Flutter installed.
    """.trimIndent()
  }

  fun populateReactNativeProject(
    files: LinkedHashMap<String, String>,
    appName: String,
    slugName: String,
    promptSummary: String,
  ) {
    val safeSlug = slugName.lowercase().replace(Regex("[^a-z0-9-]"), "-").trim('-').ifBlank { "guard-rn-app" }
    val safeName = appName.replace("\"", "'")
    val safePrompt = promptSummary.replace("\"", "'")
    files["package.json"] = """
      {
        "name": "$safeSlug",
        "version": "1.0.0",
        "main": "node_modules/expo/AppEntry.js",
        "scripts": {
          "start": "expo start",
          "android": "expo start --android"
        },
        "dependencies": {
          "expo": "~51.0.0",
          "react": "18.2.0",
          "react-native": "0.74.5"
        }
      }
    """.trimIndent()

    files["app.json"] = """
      {
        "expo": {
          "name": "$safeName",
          "slug": "$safeSlug",
          "version": "1.0.0",
          "android": {
            "package": "com.example.${safeSlug.replace("-", "")}"
          }
        }
      }
    """.trimIndent()

    files["App.js"] = """
      import React, { useState } from 'react';
      import { SafeAreaView, View, Text, TextInput, Pressable, FlatList, StyleSheet } from 'react-native';

      export default function App() {
        const [input, setInput] = useState('');
        const [items, setItems] = useState([]);

        const addItem = () => {
          const v = input.trim();
          if (!v) return;
          setItems([v, ...items]);
          setInput('');
        };

        return (
          <SafeAreaView style={styles.root}>
            <Text style={styles.title}>$safeName</Text>
            <Text style={styles.sub}>$safePrompt</Text>
            <View style={styles.row}>
              <TextInput
                style={styles.input}
                placeholder="Add item..."
                placeholderTextColor="#94a3b8"
                value={input}
                onChangeText={setInput}
              />
              <Pressable style={styles.btn} onPress={addItem}>
                <Text style={styles.btnText}>Add</Text>
              </Pressable>
            </View>
            <FlatList
              data={items}
              keyExtractor={(_, i) => String(i)}
              renderItem={({ item, index }) => (
                <View style={styles.card}>
                  <Text style={styles.itemText}>{item}</Text>
                  <Pressable onPress={() => setItems(items.filter((_, idx) => idx !== index))}>
                    <Text style={styles.del}>Delete</Text>
                  </Pressable>
                </View>
              )}
            />
          </SafeAreaView>
        );
      }

      const styles = StyleSheet.create({
        root: { flex: 1, backgroundColor: '#0b1120', padding: 16 },
        title: { color: '#f8fafc', fontSize: 22, fontWeight: '700' },
        sub: { color: '#94a3b8', marginTop: 4, marginBottom: 14 },
        row: { flexDirection: 'row', gap: 8, marginBottom: 12 },
        input: { flex: 1, backgroundColor: '#1e293b', color: '#fff', borderRadius: 10, paddingHorizontal: 12, paddingVertical: 10 },
        btn: { backgroundColor: '#38bdf8', borderRadius: 10, paddingHorizontal: 16, justifyContent: 'center' },
        btnText: { color: '#06131f', fontWeight: '700' },
        card: { backgroundColor: '#1e293b', padding: 12, borderRadius: 10, marginBottom: 8, flexDirection: 'row', justifyContent: 'space-between' },
        itemText: { color: '#f1f5f9' },
        del: { color: '#f87171', fontWeight: '600' },
      });
    """.trimIndent()

    files["README.md"] = """
      # $appName (React Native / Expo)
      Generated by DeviceGuard - APK Builder.
      Run locally with `npm install && npx expo start`, or generate an Android build with `npx expo prebuild --platform android` / EAS Build.
    """.trimIndent()
  }
}
