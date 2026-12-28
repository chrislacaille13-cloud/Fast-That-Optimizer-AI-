package com.example.core.vm

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.util.Base64
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.NetworkInterface
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class TerminalLineKind {
  PROMPT,
  OUTPUT,
  SUCCESS,
  WARN,
  ERROR,
  INFO,
}

data class TerminalLine(
  val id: Long,
  val text: String,
  val kind: TerminalLineKind,
)

data class VmSessionState(
  val vmId: String,
  val cwd: String = "/home/user",
  val env: Map<String, String> = emptyMap(),
  val commandHistory: List<String> = emptyList(),
  val lines: List<TerminalLine> = emptyList(),
)

data class CommandExecutionOutcome(
  val updatedSession: VmSessionState,
  val filesystemChanged: Boolean = false,
  val snapshotRequested: Boolean = false,
  val resetRequested: Boolean = false,
)

class VmCommandExecutor(
  private val context: Context,
  private val workspaceManager: VmWorkspaceManager,
  private val vmLabEngine: VmLabEngine,
) {
  private var nextLineId = 1L

  fun createInitialSession(instance: VmInstance): VmSessionState {
    val banner = buildList {
      add(line("Booted ${instance.name} [${instance.profile.label}]", TerminalLineKind.SUCCESS))
      add(line("Sandbox root: isolated private storage (no host access / no kernel hypervisor)", TerminalLineKind.INFO))
      add(
        line(
          "Network: ${if (instance.networkIsolated) "ISOLATED (blocked)" else "App-controlled"}  •  Type 'help' or tap a quick command below.",
          TerminalLineKind.INFO,
        ),
      )
      add(line("", TerminalLineKind.OUTPUT))
    }
    return VmSessionState(
      vmId = instance.id,
      cwd = "/home/user",
      env = mapOf(
        "USER" to instance.profile.defaultPromptUser,
        "HOME" to "/home/user",
        "HOSTNAME" to instance.profile.hostname,
        "VM_PROFILE" to instance.profile.name,
        "SANDBOX_MODE" to "ISOLATED_FS",
      ),
      lines = banner,
    )
  }

  fun formatPrompt(instance: VmInstance, cwd: String): String {
    return when (instance.profile) {
      VmProfileType.WINDOWS -> {
        val winPath = cwd.replace('/', '\\').trimStart('\\').ifEmpty { "" }
        if (winPath.isEmpty()) "C:\\sandbox>" else "C:\\sandbox\\$winPath>"
      }
      VmProfileType.ANDROID -> "${instance.profile.defaultPromptUser}@${instance.profile.hostname}:$cwd $"
      VmProfileType.LINUX, VmProfileType.SCRATCH -> {
        val pretty = if (cwd == "/home/user") "~" else cwd.replaceFirst("/home/user/", "~/")
        "${instance.profile.defaultPromptUser}@${instance.profile.hostname}:$pretty$"
      }
    }
  }

  suspend fun execute(
    instance: VmInstance,
    session: VmSessionState,
    rawInput: String,
    offlineMode: Boolean,
  ): CommandExecutionOutcome = withContext(Dispatchers.IO) {
    val trimmed = rawInput.trim()
    val promptStr = "${formatPrompt(instance, session.cwd)} $trimmed"
    if (trimmed.isEmpty()) {
      return@withContext CommandExecutionOutcome(session)
    }

    val newHistory = (session.commandHistory + trimmed).takeLast(50)

    // Detect pasted multi-line or single-line-squashed Termux/Linux APK build scripts
    val lowerTrimmed = trimmed.lowercase(Locale.US)
    val looksLikeShebangScript = trimmed.startsWith("#!") && (
      trimmed.length > 40 || trimmed.contains('\n') || lowerTrimmed.contains("src_build") ||
        lowerTrimmed.contains("gradle") || lowerTrimmed.contains("keytool") || lowerTrimmed.contains("flutter")
      )
    val looksLikePastedApkBuildScript = looksLikeShebangScript ||
      (lowerTrimmed.contains("src_build") && (lowerTrimmed.contains("keytool") || lowerTrimmed.contains("gradle"))) ||
      (lowerTrimmed.contains("keytool") && lowerTrimmed.contains("debug.keystore")) ||
      (lowerTrimmed.contains("settings.gradle") && lowerTrimmed.contains("assembledebug"))

    if (looksLikePastedApkBuildScript) {
      val displayPrompt = "${formatPrompt(instance, session.cwd)} [pasted build-apk-local.sh script]"
      val notice = listOf(
        line(displayPrompt, TerminalLineKind.PROMPT),
        line("Detected a Termux / Linux APK compiler script (build-apk-local.sh).", TerminalLineKind.WARN),
        line("This script requires external tools (pkg, gradle, keytool, JDK, AAPT2) that cannot run inside Android's isolated built-in sandbox.", TerminalLineKind.INFO),
        line("How to build a real installable .apk right now:", TerminalLineKind.INFO),
        line("  1) Open APK Lab → 'Compile ZIP → APK on GitHub' (tap Setup Help for a free GitHub token link).", TerminalLineKind.SUCCESS),
        line("  2) Or paste build-apk-local.sh inside Termux / PRoot Ubuntu / Linux PC after running:", TerminalLineKind.OUTPUT),
        line("     pkg install -y openjdk-17 unzip wget gradle", TerminalLineKind.OUTPUT),
        line("  3) Inside this built-in VM, run 'zip2apk' to audit ZIPs, extract bundled .apk files & generate scripts.", TerminalLineKind.SUCCESS),
      )
      return@withContext CommandExecutionOutcome(
        updatedSession = session.copy(
          commandHistory = newHistory,
          lines = (session.lines + notice).takeLast(400),
        ),
      )
    }

    // Support sequential chaining with ' && ' or ' ; ' safely (avoid splitting inside quotes trivially by simple check)
    val chainSep = when {
      " && " in trimmed -> " && "
      " ; " in trimmed -> " ; "
      else -> null
    }
    if (chainSep != null) {
      var curSession = session.copy(
        commandHistory = newHistory,
        lines = (session.lines + line(promptStr, TerminalLineKind.PROMPT)).takeLast(400),
      )
      var anyFs = false
      var anySnap = false
      var anyReset = false
      for (part in trimmed.split(chainSep)) {
        val sub = part.trim()
        if (sub.isEmpty()) continue
        val res = executeSingle(instance, curSession, sub, offlineMode, recordPrompt = false)
        curSession = res.updatedSession
        if (res.filesystemChanged) anyFs = true
        if (res.snapshotRequested) anySnap = true
        if (res.resetRequested) anyReset = true
        val hadErr = chainSep == " && " && curSession.lines.takeLast(6).any { it.kind == TerminalLineKind.ERROR }
        if (hadErr) break
      }
      return@withContext CommandExecutionOutcome(
        updatedSession = curSession.copy(commandHistory = newHistory),
        filesystemChanged = anyFs,
        snapshotRequested = anySnap,
        resetRequested = anyReset,
      )
    }

    return@withContext executeSingle(instance, session.copy(commandHistory = newHistory), trimmed, offlineMode, recordPrompt = true)
  }

  private suspend fun executeSingle(
    instance: VmInstance,
    session: VmSessionState,
    trimmed: String,
    offlineMode: Boolean,
    recordPrompt: Boolean,
  ): CommandExecutionOutcome {
    val promptStr = "${formatPrompt(instance, session.cwd)} $trimmed"
    val newHistory = session.commandHistory
    val baseLines = if (recordPrompt) {
      (session.lines + line(promptStr, TerminalLineKind.PROMPT)).takeLast(400)
    } else {
      session.lines
    }

    // Handle output pipe filter (' | grep ...', ' | head ...', ' | tail ...', ' | wc', ' | sort')
    val pipeSplit = trimmed.split(" | ", limit = 2)
    val beforePipe = pipeSplit[0].trim()
    val pipeFilter = pipeSplit.getOrNull(1)?.trim()

    // Handle output redirection (> or >>) safely for simple commands
    val redirectAppend = beforePipe.contains(" >> ")
    val redirectOverwrite = !redirectAppend && beforePipe.contains(" > ")
    val (cmdPart, redirectTarget) = when {
      redirectAppend -> {
        val parts = beforePipe.split(" >> ", limit = 2)
        parts[0].trim() to parts[1].trim()
      }
      redirectOverwrite -> {
        val parts = beforePipe.split(" > ", limit = 2)
        parts[0].trim() to parts[1].trim()
      }
      else -> beforePipe to null
    }

    val tokens = tokenize(cmdPart)
    if (tokens.isEmpty()) {
      return CommandExecutionOutcome(session.copy(commandHistory = newHistory, lines = baseLines))
    }

    val cmd = tokens[0].lowercase(Locale.US)
    val args = tokens.drop(1)
    var nextCwd = session.cwd
    var nextEnv = session.env.toMutableMap()
    var fsChanged = false
    var clearScreen = false
    var snapshotReq = false
    var resetReq = false
    val out = mutableListOf<TerminalLine>()

    fun print(text: String, kind: TerminalLineKind = TerminalLineKind.OUTPUT) {
      out.add(line(text, kind))
    }

    when (cmd) {
      "help", "?" -> {
        print("Built-in Sandbox Commands (supports && chaining, | pipes, > / >>):", TerminalLineKind.INFO)
        print("  ls [-la] / dir [path]     List files in sandbox directory")
        print("  pwd / cd <dir>            Print or change virtual directory")
        print("  mkdir / touch / rm [-r]   Create or delete files & folders")
        print("  cp / mv <src> <dst>       Copy or move files inside sandbox")
        print("  cat / head / tail / wc    Read, slice, or count file lines/words")
        print("  grep / sort / uniq        Filter, sort, or deduplicate text")
        print("  diff <f1> <f2>            Compare two sandbox files line by line")
        print("  hexdump / strings <file>  Inspect binary hex bytes or ASCII strings")
        print("  apkprobe <apk>            Deep APK DEX, ABI (.so), cert & manifest audit")
        print("  inspect <file>            Header magic, SHA-256 & archive entries")
        print("  zip <dir> <out.zip>       Archive sandbox folder into a ZIP file")
        print("  unzip <zip> [dest]        Safely extract ZIP/APK with Zip-Slip guard")
        print("  zip2apk <zip>             Audit ZIP for APK build or extract embedded .apk")
        print("  calc <expr> / base64      Math expression & Base64 encode/decode")
        print("  sha256sum / md5sum <file> Compute cryptographic digests")
        print("  run <script.sh>           Execute each command in a sandbox script")
        print("  dryrun / ps / ifconfig    Cache dry-run, VM processes & net adapters")
        print("  uname / free / df / lscpu Real device hardware & sandbox quota stats")
        print("  env / export K=V / nettest Environment vars & network firewall check")
        print("  snapshot / reset-fs       Save ZIP snapshot or reset sandbox")
        print("  history / clear / cls     Command history or clear console")
      }

      "clear", "cls" -> {
        clearScreen = true
      }

      "pwd" -> {
        if (instance.profile == VmProfileType.WINDOWS) {
          val win = nextCwd.replace('/', '\\').trimStart('\\')
          print(if (win.isEmpty()) "C:\\sandbox" else "C:\\sandbox\\$win")
        } else {
          print(nextCwd)
        }
      }

      "whoami" -> print(nextEnv["USER"] ?: instance.profile.defaultPromptUser)
      "hostname" -> print(nextEnv["HOSTNAME"] ?: instance.profile.hostname)
      "date" -> print(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM).format(Date()))
      "uptime" -> {
        val secs = SystemClock.elapsedRealtime() / 1000L
        val mins = (secs / 60L) % 60L
        val hrs = secs / 3600L
        print("host up ${hrs}h ${mins}m  •  sandbox profile: ${instance.profile.shortLabel}")
      }

      "ls", "dir" -> {
        val showDetails = args.any { it.startsWith("-") && (it.contains("l") || it.contains("a")) } || cmd == "dir"
        val targetArg = args.firstOrNull { !it.startsWith("-") } ?: "."
        val dir = workspaceManager.resolveSafeFile(instance.id, nextCwd, targetArg)
        if (dir == null) {
          print("Access denied: path outside isolated VM sandbox.", TerminalLineKind.ERROR)
        } else if (!dir.exists()) {
          print("ls: cannot access '$targetArg': No such file or directory", TerminalLineKind.ERROR)
        } else if (dir.isFile) {
          print("${formatSize(dir.length()).padStart(9)}  ${dir.name}")
        } else {
          val entries = dir.listFiles().orEmpty()
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase(Locale.US) })
          if (entries.isEmpty()) {
            print("(empty directory)", TerminalLineKind.INFO)
          } else if (showDetails) {
            entries.forEach { f ->
              val tag = if (f.isDirectory) "d" else "-"
              val sz = if (f.isDirectory) "<DIR>" else formatSize(f.length())
              print("$tag  ${sz.padStart(9)}  ${f.name}${if (f.isDirectory) "/" else ""}")
            }
          } else {
            print(entries.joinToString("  ") { if (it.isDirectory) "${it.name}/" else it.name })
          }
        }
      }

      "cd" -> {
        val target = args.firstOrNull() ?: "/home/user"
        val resolved = workspaceManager.resolveSafeFile(instance.id, nextCwd, target)
        if (resolved == null) {
          print("cd: blocked — cannot leave isolated VM root.", TerminalLineKind.ERROR)
        } else if (!resolved.exists() || !resolved.isDirectory) {
          print("cd: $target: No such directory", TerminalLineKind.ERROR)
        } else {
          nextCwd = workspaceManager.toVirtualPath(instance.id, resolved)
        }
      }

      "mkdir", "md" -> {
        if (args.isEmpty()) {
          print("usage: mkdir <directory>", TerminalLineKind.WARN)
        } else {
          args.filterNot { it.startsWith("-") }.forEach { name ->
            val target = workspaceManager.resolveSafeFile(instance.id, nextCwd, name)
            if (target == null) {
              print("mkdir: blocked outside sandbox: $name", TerminalLineKind.ERROR)
            } else if (target.mkdirs() || target.isDirectory) {
              fsChanged = true
              print("Created ${workspaceManager.toVirtualPath(instance.id, target)}", TerminalLineKind.SUCCESS)
            } else {
              print("mkdir: failed to create $name", TerminalLineKind.ERROR)
            }
          }
        }
      }

      "touch" -> {
        if (args.isEmpty()) {
          print("usage: touch <filename>", TerminalLineKind.WARN)
        } else {
          val target = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[0])
          if (target == null) {
            print("touch: blocked outside sandbox.", TerminalLineKind.ERROR)
          } else {
            target.parentFile?.mkdirs()
            if (!target.exists()) target.writeText("", Charsets.UTF_8)
            else target.setLastModified(System.currentTimeMillis())
            fsChanged = true
            print("Updated ${workspaceManager.toVirtualPath(instance.id, target)}", TerminalLineKind.SUCCESS)
          }
        }
      }

      "echo" -> {
        val text = expandEnv(args.joinToString(" "), nextEnv)
        print(text)
      }

      "cat", "type" -> {
        val name = args.firstOrNull()
        if (name == null) {
          print("usage: $cmd <file>", TerminalLineKind.WARN)
        } else {
          val file = workspaceManager.resolveSafeFile(instance.id, nextCwd, name)
          if (file == null) {
            print("$cmd: path blocked outside sandbox.", TerminalLineKind.ERROR)
          } else if (!file.exists()) {
            print("$cmd: $name: No such file", TerminalLineKind.ERROR)
          } else if (file.isDirectory) {
            print("$cmd: $name: Is a directory", TerminalLineKind.ERROR)
          } else if (file.length() > 64_000L) {
            print("$cmd: file is larger than 64 KB — use 'inspect $name' instead.", TerminalLineKind.WARN)
          } else {
            file.readText(Charsets.UTF_8).lines().take(120).forEach { print(it) }
          }
        }
      }

      "head", "tail" -> {
        val name = args.firstOrNull()
        if (name == null) {
          print("usage: $cmd <file>", TerminalLineKind.WARN)
        } else {
          val file = workspaceManager.resolveSafeFile(instance.id, nextCwd, name)
          if (file == null || !file.exists() || !file.isFile) {
            print("$cmd: file not found: $name", TerminalLineKind.ERROR)
          } else {
            val all = file.readLines(Charsets.UTF_8)
            val slice = if (cmd == "head") all.take(15) else all.takeLast(15)
            slice.forEach { print(it) }
          }
        }
      }

      "wc" -> {
        val name = args.firstOrNull()
        val file = if (name != null) workspaceManager.resolveSafeFile(instance.id, nextCwd, name) else null
        if (file == null || !file.exists() || !file.isFile) {
          print("usage: wc <file>", TerminalLineKind.WARN)
        } else {
          val txt = file.readText(Charsets.UTF_8)
          val linesCount = txt.lines().size
          val wordsCount = txt.split(Regex("\\s+")).count { it.isNotBlank() }
          print("$linesCount lines  $wordsCount words  ${file.length()} bytes  ${file.name}")
        }
      }

      "grep" -> {
        if (args.size < 2) {
          print("usage: grep <term> <file>", TerminalLineKind.WARN)
        } else {
          val needle = args[0]
          val file = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[1])
          if (file == null || !file.exists() || !file.isFile) {
            print("grep: file not found: ${args[1]}", TerminalLineKind.ERROR)
          } else {
            val matches = file.readLines(Charsets.UTF_8)
              .mapIndexedNotNull { idx, ln -> if (ln.contains(needle, ignoreCase = true)) "${idx + 1}: $ln" else null }
            if (matches.isEmpty()) print("(no matches)", TerminalLineKind.INFO)
            else matches.take(40).forEach { print(it) }
          }
        }
      }

      "rm", "del", "rd" -> {
        val recursive = args.any { it == "-r" || it == "-rf" || it == "/s" }
        val targets = args.filterNot { it.startsWith("-") || it.equals("/s", ignoreCase = true) }
        if (targets.isEmpty()) {
          print("usage: rm [-r] <path>", TerminalLineKind.WARN)
        } else {
          val root = workspaceManager.fsRoot(instance.id).canonicalFile
          targets.forEach { t ->
            val target = workspaceManager.resolveSafeFile(instance.id, nextCwd, t)
            if (target == null || target.canonicalPath == root.path) {
              print("rm: cannot remove sandbox root or outside path.", TerminalLineKind.ERROR)
            } else if (!target.exists()) {
              print("rm: cannot remove '$t': No such file or directory", TerminalLineKind.ERROR)
            } else if (target.isDirectory && !recursive) {
              print("rm: '$t' is a directory (use rm -r)", TerminalLineKind.WARN)
            } else {
              val ok = target.deleteRecursively()
              if (ok) {
                fsChanged = true
                print("Removed $t", TerminalLineKind.SUCCESS)
              } else {
                print("rm: failed to delete $t", TerminalLineKind.ERROR)
              }
            }
          }
        }
      }

      "cp", "copy" -> {
        if (args.size < 2) {
          print("usage: cp <source> <destination>", TerminalLineKind.WARN)
        } else {
          val src = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[0])
          val dst = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[1])
          if (src == null || dst == null || !src.exists()) {
            print("cp: invalid source or destination.", TerminalLineKind.ERROR)
          } else {
            val finalDst = if (dst.isDirectory) File(dst, src.name) else dst
            finalDst.parentFile?.mkdirs()
            runCatching { src.copyRecursively(finalDst, overwrite = true) }
              .onSuccess {
                fsChanged = true
                print("Copied -> ${workspaceManager.toVirtualPath(instance.id, finalDst)}", TerminalLineKind.SUCCESS)
              }
              .onFailure { print("cp: ${it.message}", TerminalLineKind.ERROR) }
          }
        }
      }

      "mv", "move" -> {
        if (args.size < 2) {
          print("usage: mv <source> <destination>", TerminalLineKind.WARN)
        } else {
          val src = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[0])
          val dst = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[1])
          if (src == null || dst == null || !src.exists()) {
            print("mv: invalid source or destination.", TerminalLineKind.ERROR)
          } else {
            val finalDst = if (dst.isDirectory) File(dst, src.name) else dst
            finalDst.parentFile?.mkdirs()
            if (src.renameTo(finalDst)) {
              fsChanged = true
              print("Moved -> ${workspaceManager.toVirtualPath(instance.id, finalDst)}", TerminalLineKind.SUCCESS)
            } else {
              print("mv: failed to move ${args[0]}", TerminalLineKind.ERROR)
            }
          }
        }
      }

      "tree" -> {
        val start = workspaceManager.resolveSafeFile(instance.id, nextCwd, args.firstOrNull() ?: ".")
        if (start == null || !start.exists()) {
          print("tree: path not found.", TerminalLineKind.ERROR)
        } else {
          print(workspaceManager.toVirtualPath(instance.id, start))
          val linesBuf = mutableListOf<String>()
          buildTree(start, "", linesBuf, 0)
          linesBuf.take(80).forEach { print(it) }
        }
      }

      "find" -> {
        val query = args.firstOrNull().orEmpty()
        val root = workspaceManager.resolveSafeFile(instance.id, nextCwd, ".")
        if (root != null) {
          val hits = root.walkTopDown()
            .filter { it != root && (query.isEmpty() || it.name.contains(query, ignoreCase = true)) }
            .take(60)
            .map { workspaceManager.toVirtualPath(instance.id, it) }
            .toList()
          if (hits.isEmpty()) print("(no matches)", TerminalLineKind.INFO)
          else hits.forEach { print(it) }
        }
      }

      "stat", "du" -> {
        val target = workspaceManager.resolveSafeFile(instance.id, nextCwd, args.firstOrNull() ?: ".")
        if (target == null || !target.exists()) {
          print("$cmd: path not found.", TerminalLineKind.ERROR)
        } else if (target.isFile) {
          print("Path: ${workspaceManager.toVirtualPath(instance.id, target)}")
          print("Size: ${target.length()} bytes (${formatSize(target.length())})")
          print("Modified: ${DateFormat.getDateTimeInstance().format(Date(target.lastModified()))}")
        } else {
          var total = 0L
          var files = 0
          target.walkTopDown().filter { it.isFile }.forEach {
            files++
            total += it.length()
          }
          print("${formatSize(total)} across $files file(s) in ${workspaceManager.toVirtualPath(instance.id, target)}")
        }
      }

      "sha256sum", "md5sum" -> {
        val algo = if (cmd == "sha256sum") "SHA-256" else "MD5"
        val name = args.firstOrNull()
        val file = if (name != null) workspaceManager.resolveSafeFile(instance.id, nextCwd, name) else null
        if (file == null || !file.exists() || !file.isFile) {
          print("usage: $cmd <file>", TerminalLineKind.WARN)
        } else {
          val hash = hashFile(file, algo)
          print("$hash  ${file.name}")
        }
      }

      "inspect" -> {
        val name = args.firstOrNull()
        if (name == null) {
          print("usage: inspect <file>  (example: inspect /apps/test.apk)", TerminalLineKind.WARN)
        } else {
          val result = workspaceManager.inspectVirtualFile(instance.id, nextCwd, name)
          result.onSuccess { info ->
            print("File: ${info.virtualPath}", TerminalLineKind.SUCCESS)
            print("Type: ${info.detectedType}")
            print("Size: ${formatSize(info.sizeBytes)} (${info.sizeBytes} B)")
            print("SHA-256: ${info.sha256}")
            if (info.isArchive) {
              print("Archive entries: ${info.archiveEntryCount}")
              info.archiveHighlights.forEach { print("  • $it") }
            }
          }.onFailure {
            print("inspect: ${it.message}", TerminalLineKind.ERROR)
          }
        }
      }

      "run" -> {
        val scriptName = args.firstOrNull()
        val scriptFile = if (scriptName != null) workspaceManager.resolveSafeFile(instance.id, nextCwd, scriptName) else null
        if (scriptFile == null || !scriptFile.exists() || !scriptFile.isFile) {
          print("usage: run <script.sh>  (try: run check.sh)", TerminalLineKind.WARN)
        } else {
          val scriptLines = scriptFile.readLines(Charsets.UTF_8)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("run ") }
            .take(20)
          var curSession = session.copy(cwd = nextCwd, env = nextEnv, commandHistory = newHistory, lines = baseLines)
          print("Running ${scriptFile.name} (${scriptLines.size} commands)…", TerminalLineKind.INFO)
          curSession = curSession.copy(lines = (curSession.lines + out).takeLast(400))
          for (subCmd in scriptLines) {
            val res = execute(instance, curSession, subCmd, offlineMode)
            curSession = res.updatedSession
            if (res.filesystemChanged) fsChanged = true
          }
          return CommandExecutionOutcome(updatedSession = curSession, filesystemChanged = fsChanged)
        }
      }

      "dryrun" -> {
        val dry = vmLabEngine.runDryRunSandboxTest()
        print("Dry-Run Optimizer Preview (NOTHING deleted):", TerminalLineKind.SUCCESS)
        print("  Cache preview: ${dry.cacheFileCount} files (${formatSize(dry.cacheBytes)})")
        print("  Stale temp preview: ${dry.staleTempCount} files (${formatSize(dry.staleTempBytes)})")
        print("  SHA-256 readback: ${if (dry.sha256CheckPassed) "PASS" else "FAIL"} (${dry.testHashPrefix}…)")
      }

      "uname", "ver", "systeminfo" -> {
        print("Workspace: ${instance.name} [${instance.profile.label}]")
        print("Host OS: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})  ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}")
        print("Model: ${Build.MANUFACTURER} ${Build.MODEL}")
        print("Isolation: Private app storage (no root, no host kernel hypervisor)")
      }

      "free" -> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val totalMb = mi.totalMem / (1024L * 1024L)
        val freeMb = mi.availMem / (1024L * 1024L)
        val usedMb = (totalMb - freeMb).coerceAtLeast(0L)
        print("Host RAM:   total ${totalMb} MB   used ${usedMb} MB   available ${freeMb} MB")
        print("VM Quota:   configured soft limit ${instance.ramLimitMb} MB")
      }

      "df" -> {
        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val freeBytes = stat?.let { it.availableBlocksLong * it.blockSizeLong } ?: 0L
        val totalBytes = stat?.let { it.blockCountLong * it.blockSizeLong } ?: 0L
        print("Host /data: total ${formatSize(totalBytes)}   free ${formatSize(freeBytes)}")
        val used = workspaceManager.fsRoot(instance.id).walkTopDown().filter { it.isFile }.sumOf { it.length() }
        print("VM storage: used ${formatSize(used)} / quota ${instance.storageLimitMb} MB")
      }

      "lscpu" -> {
        print("CPU cores: ${Runtime.getRuntime().availableProcessors()}")
        print("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
        print("Hardware: ${Build.HARDWARE}")
      }

      "getprop" -> {
        print("ro.product.manufacturer=${Build.MANUFACTURER}")
        print("ro.product.model=${Build.MODEL}")
        print("ro.build.version.release=${Build.VERSION.RELEASE}")
        print("ro.build.version.sdk=${Build.VERSION.SDK_INT}")
        print("ro.product.cpu.abi=${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}")
        print("ro.sandbox.isolated=true")
      }

      "env", "set" -> {
        nextEnv.forEach { (k, v) -> print("$k=$v") }
      }

      "export" -> {
        val assignment = args.joinToString(" ")
        if (!assignment.contains("=")) {
          print("usage: export KEY=VALUE", TerminalLineKind.WARN)
        } else {
          val (k, v) = assignment.split("=", limit = 2)
          if (k.isNotBlank()) {
            nextEnv[k.trim()] = v.trim()
            print("Set ${k.trim()}=${v.trim()}", TerminalLineKind.SUCCESS)
          }
        }
      }

      "nettest" -> {
        when {
          offlineMode -> print("BLOCKED: Global Offline Mode is ON. All app networking is cut off.", TerminalLineKind.WARN)
          instance.networkIsolated -> print("BLOCKED: This VM has Network Isolation enabled (toggle in VM header).", TerminalLineKind.WARN)
          else -> print("Network test allowed by sandbox policy (no outbound packet sent in local shell).", TerminalLineKind.INFO)
        }
      }

      "snapshot" -> {
        snapshotReq = true
        print("Requesting ZIP snapshot of ${instance.name}…", TerminalLineKind.INFO)
      }

      "reset-fs" -> {
        resetReq = true
        nextCwd = "/home/user"
        print("Requesting clean filesystem reset…", TerminalLineKind.WARN)
      }

      "history" -> {
        newHistory.forEachIndexed { idx, h -> print("  ${idx + 1}  $h") }
      }

      "sort", "uniq" -> {
        val name = args.firstOrNull()
        val file = if (name != null) workspaceManager.resolveSafeFile(instance.id, nextCwd, name) else null
        if (file == null || !file.exists() || !file.isFile) {
          print("usage: $cmd <file>", TerminalLineKind.WARN)
        } else {
          val lines = file.readLines(Charsets.UTF_8)
          val processed = if (cmd == "sort") lines.sorted() else lines.distinct()
          processed.take(120).forEach { print(it) }
        }
      }

      "diff" -> {
        if (args.size < 2) {
          print("usage: diff <file1> <file2>", TerminalLineKind.WARN)
        } else {
          val f1 = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[0])
          val f2 = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[1])
          if (f1 == null || f2 == null || !f1.isFile || !f2.isFile) {
            print("diff: both files must exist inside the sandbox.", TerminalLineKind.ERROR)
          } else {
            val l1 = f1.readLines(Charsets.UTF_8)
            val l2 = f2.readLines(Charsets.UTF_8)
            val maxLines = maxOf(l1.size, l2.size).coerceAtMost(150)
            var diffs = 0
            for (i in 0 until maxLines) {
              val a = l1.getOrNull(i)
              val b = l2.getOrNull(i)
              if (a != b) {
                diffs++
                if (a != null) print("- ${i + 1}: $a", TerminalLineKind.ERROR)
                if (b != null) print("+ ${i + 1}: $b", TerminalLineKind.SUCCESS)
              }
            }
            if (diffs == 0) print("Files are identical (${l1.size} lines).", TerminalLineKind.SUCCESS)
            else print("Found $diffs differing line(s).", TerminalLineKind.INFO)
          }
        }
      }

      "hexdump" -> {
        val name = args.firstOrNull()
        val limit = args.getOrNull(1)?.toIntOrNull()?.coerceIn(16, 512) ?: 160
        val file = if (name != null) workspaceManager.resolveSafeFile(instance.id, nextCwd, name) else null
        if (file == null || !file.isFile) {
          print("usage: hexdump <file> [maxBytes]", TerminalLineKind.WARN)
        } else {
          val buf = ByteArray(limit)
          val read = FileInputStream(file).use { it.read(buf) }.coerceAtLeast(0)
          var offset = 0
          while (offset < read) {
            val end = minOf(offset + 8, read)
            val hex = (offset until end).joinToString(" ") { "%02X".format(buf[it]) }.padEnd(23)
            val ascii = (offset until end).map { idx ->
              val v = buf[idx].toInt() and 0xFF
              if (v in 32..126) v.toChar() else '.'
            }.joinToString("")
            print("%04X:  %s  |%s|".format(offset, hex, ascii))
            offset += 8
          }
        }
      }

      "strings" -> {
        val name = args.firstOrNull()
        val file = if (name != null) workspaceManager.resolveSafeFile(instance.id, nextCwd, name) else null
        if (file == null || !file.isFile) {
          print("usage: strings <file>  (extracts printable ASCII strings)", TerminalLineKind.WARN)
        } else {
          val extracted = mutableListOf<String>()
          val cur = StringBuilder()
          val maxRead = minOf(file.length(), 256_000L).toInt()
          val data = ByteArray(maxRead)
          FileInputStream(file).use { it.read(data) }
          for (b in data) {
            val c = b.toInt() and 0xFF
            if (c in 32..126) {
              cur.append(c.toChar())
            } else {
              if (cur.length >= 5) extracted.add(cur.toString())
              cur.clear()
              if (extracted.size >= 80) break
            }
          }
          if (cur.length >= 5 && extracted.size < 80) extracted.add(cur.toString())
          if (extracted.isEmpty()) print("(no ASCII strings >= 5 chars)", TerminalLineKind.INFO)
          else extracted.forEach { print(it) }
        }
      }

      "apkprobe" -> {
        val name = args.firstOrNull()
        val file = if (name != null) workspaceManager.resolveSafeFile(instance.id, nextCwd, name) else null
        if (file == null || !file.isFile) {
          print("usage: apkprobe </apps/your.apk>", TerminalLineKind.WARN)
        } else {
          val info = workspaceManager.inspectVirtualFile(instance.id, nextCwd, name!!).getOrNull()
          if (info == null || !info.isArchive) {
            print("apkprobe: ${file.name} is not a valid ZIP/APK archive.", TerminalLineKind.ERROR)
          } else {
            var dexCount = 0
            val nativeAbis = linkedSetOf<String>()
            val certs = mutableListOf<String>()
            var hasManifest = false
            runCatching {
              ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zis ->
                var e = zis.nextEntry
                var count = 0
                while (e != null && count < 4000) {
                  count++
                  val n = e.name
                  if (n == "AndroidManifest.xml") hasManifest = true
                  if (n.endsWith(".dex")) dexCount++
                  if (n.startsWith("lib/")) {
                    n.removePrefix("lib/").substringBefore('/').takeIf { it.isNotBlank() }?.let { nativeAbis.add(it) }
                  }
                  if (n.startsWith("META-INF/") && (n.endsWith(".RSA") || n.endsWith(".DSA") || n.endsWith(".EC"))) {
                    certs.add(n)
                  }
                  zis.closeEntry()
                  e = zis.nextEntry
                }
              }
            }
            print("APK Deep Probe: ${info.fileName}", TerminalLineKind.SUCCESS)
            print("  SHA-256: ${info.sha256}")
            print("  Manifest present: ${if (hasManifest) "Yes" else "No (plain ZIP)"}")
            print("  DEX bytecode files: $dexCount")
            print("  Native ABIs (.so): ${if (nativeAbis.isEmpty()) "None (pure Dalvik/Kotlin)" else nativeAbis.joinToString(", ")}")
            print("  Signing certs: ${if (certs.isEmpty()) "v2/v3 only or unsigned" else certs.joinToString(", ")}")
          }
        }
      }

      "zip", "sandbox-zip" -> {
        if (args.size < 2) {
          print("usage: zip <sourceDirOrFile> <archive.zip>", TerminalLineKind.WARN)
        } else {
          val src = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[0])
          val dst = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[1])
          if (src == null || dst == null || !src.exists()) {
            print("zip: invalid source or destination path.", TerminalLineKind.ERROR)
          } else {
            dst.parentFile?.mkdirs()
            var count = 0
            ZipOutputStream(BufferedOutputStream(FileOutputStream(dst))).use { zos ->
              src.walkTopDown().filter { it.isFile && it.canonicalPath != dst.canonicalPath }.forEach { f ->
                val rel = if (src.isFile) f.name else f.relativeTo(src).path.replace(File.separatorChar, '/')
                zos.putNextEntry(ZipEntry(rel))
                FileInputStream(f).use { it.copyTo(zos) }
                zos.closeEntry()
                count++
              }
            }
            fsChanged = true
            print("Archived $count file(s) -> ${workspaceManager.toVirtualPath(instance.id, dst)} (${formatSize(dst.length())})", TerminalLineKind.SUCCESS)
          }
        }
      }

      "unzip" -> {
        if (args.isEmpty()) {
          print("usage: unzip <file.zip> [destDir]", TerminalLineKind.WARN)
        } else {
          val zipFile = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[0])
          val destDir = workspaceManager.resolveSafeFile(instance.id, nextCwd, args.getOrNull(1) ?: ".")
          if (zipFile == null || destDir == null || !zipFile.isFile) {
            print("unzip: archive not found.", TerminalLineKind.ERROR)
          } else {
            destDir.mkdirs()
            val prefix = destDir.canonicalPath + File.separator
            var extracted = 0
            var blocked = 0
            runCatching {
              ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var e = zis.nextEntry
                while (e != null && extracted < 400) {
                  val outFile = File(destDir, e.name).canonicalFile
                  if (!outFile.path.startsWith(prefix) && outFile.path != destDir.canonicalPath) {
                    blocked++
                  } else if (e.isDirectory) {
                    outFile.mkdirs()
                  } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                    extracted++
                  }
                  zis.closeEntry()
                  e = zis.nextEntry
                }
              }
            }.onSuccess {
              fsChanged = true
              print("Extracted $extracted file(s) into ${workspaceManager.toVirtualPath(instance.id, destDir)}" + if (blocked > 0) " (blocked $blocked unsafe Zip-Slip entries)" else "", TerminalLineKind.SUCCESS)
            }.onFailure {
              print("unzip failed: ${it.message}", TerminalLineKind.ERROR)
            }
          }
        }
      }

      "zip2apk" -> {
        val searchDirs = listOfNotNull(
          workspaceManager.resolveSafeFile(instance.id, nextCwd, "."),
          workspaceManager.resolveSafeFile(instance.id, "/home/user", "."),
          workspaceManager.resolveSafeFile(instance.id, "/apps", "."),
          workspaceManager.resolveSafeFile(instance.id, "/storage/imports", "."),
        ).distinctBy { it.canonicalPath }

        val targetZip: File? = if (args.isEmpty()) {
          val found = searchDirs.flatMap { d ->
            d.listFiles().orEmpty().filter { it.isFile && it.name.lowercase(Locale.US).endsWith(".zip") }
          }.distinctBy { it.canonicalPath }
          when {
            found.size == 1 -> found.first()
            found.size > 1 -> {
              print("Multiple ZIPs found — specify one:", TerminalLineKind.INFO)
              found.take(10).forEach { f ->
                print("  zip2apk ${workspaceManager.toVirtualPath(instance.id, f)}  (${formatSize(f.length())})", TerminalLineKind.OUTPUT)
              }
              null
            }
            else -> {
              print("zip2apk: no .zip files found in sandbox (/home/user, /apps, or /storage/imports).", TerminalLineKind.WARN)
              print("Tip: Open APK Lab → Saved Projects and tap 'Send to VM', or import a .zip via Files.", TerminalLineKind.INFO)
              null
            }
          }
        } else {
          val direct = workspaceManager.resolveSafeFile(instance.id, nextCwd, args[0])
          if (direct != null && direct.isFile) direct
          else {
            val baseName = args[0].substringAfterLast('/').substringAfterLast('\\')
            if (baseName.isBlank() || baseName == "." || baseName == "..") {
              print("zip2apk: invalid file name '${args[0]}'.", TerminalLineKind.ERROR)
              null
            } else {
              searchDirs.mapNotNull { d ->
                workspaceManager.resolveSafeFile(instance.id, workspaceManager.toVirtualPath(instance.id, d), baseName)
              }.firstOrNull { it.isFile }
                ?: run {
                  print("zip2apk: '${args[0]}' not found in current dir, /home/user, /apps, or /storage/imports.", TerminalLineKind.ERROR)
                  print("Run 'ls -la /apps' or 'zip2apk' with no arguments to list available ZIPs.", TerminalLineKind.INFO)
                  null
                }
            }
          }
        }

        if (targetZip != null) {
          runCatching {
            var hasGradle = false
            var hasSettingsGradle = false
            var hasGradlew = false
            var hasManifest = false
            var hasGoogleServices = false
            var hasPubspec = false
            var hasPackageJson = false
            var hasIndexHtml = false
            var appId: String? = null
            var entryCount = 0
            var extractedApks = 0
            val extractedNames = mutableListOf<String>()
            val outDir = workspaceManager.resolveSafeFile(instance.id, "/apps", ".") ?: targetZip.parentFile!!
            outDir.mkdirs()

            ZipInputStream(BufferedInputStream(FileInputStream(targetZip))).use { zis ->
              var e = zis.nextEntry
              while (e != null && entryCount < 4000) {
                entryCount++
                val name = e.name.replace('\\', '/')
                val lower = name.lowercase(Locale.US)
                if (!e.isDirectory && !name.contains("..")) {
                  when {
                    lower.endsWith("settings.gradle") || lower.endsWith("settings.gradle.kts") -> hasSettingsGradle = true
                    lower.endsWith("build.gradle") || lower.endsWith("build.gradle.kts") -> {
                      hasGradle = true
                      if (appId == null && lower.contains("app/")) {
                        val txt = readBoundedBytes(zis, 128_000).toString(Charsets.UTF_8)
                        appId = Regex("""applicationId\s*=\s*["']([^"']+)["']""").find(txt)?.groupValues?.get(1)
                          ?: Regex("""applicationId\s+["']([^"']+)["']""").find(txt)?.groupValues?.get(1)
                      }
                    }
                    lower.endsWith("/gradlew") || lower == "gradlew" -> hasGradlew = true
                    lower.endsWith("androidmanifest.xml") -> hasManifest = true
                    lower.endsWith("google-services.json") -> hasGoogleServices = true
                    lower.endsWith("pubspec.yaml") -> hasPubspec = true
                    lower.endsWith("package.json") && !lower.contains("node_modules/") -> hasPackageJson = true
                    lower.endsWith("index.html") -> hasIndexHtml = true
                    lower.endsWith(".apk") -> {
                      val baseSafe = name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
                      var safeApk = File(outDir, baseSafe)
                      var suffix = 1
                      while (safeApk.exists()) {
                        safeApk = File(outDir, "${baseSafe.removeSuffix(".apk")}_$suffix.apk")
                        suffix++
                      }
                      var copied = 0L
                      val cap = 150L * 1024L * 1024L
                      FileOutputStream(safeApk).use { fos ->
                        val buf = ByteArray(8192)
                        while (copied < cap) {
                          val r = zis.read(buf)
                          if (r <= 0) break
                          fos.write(buf, 0, r)
                          copied += r
                        }
                      }
                      val shaPrefix = hashFile(safeApk, "SHA-256").take(12)
                      extractedApks++
                      extractedNames.add(safeApk.name)
                      print("Extracted APK -> /apps/${safeApk.name} (${formatSize(safeApk.length())}, sha256=$shaPrefix…)", TerminalLineKind.SUCCESS)
                    }
                  }
                }
                zis.closeEntry()
                e = zis.nextEntry
              }
            }

            if (extractedApks > 0) {
              fsChanged = true
              print("Done! Extracted $extractedApks APK(s). Run: apkprobe /apps/${extractedNames.first()}", TerminalLineKind.INFO)
            } else {
              val stem = targetZip.name.removeSuffix(".zip").replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "project" }
              val kind = when {
                hasGradle -> "Android Gradle source project"
                hasPubspec -> "Flutter source project"
                hasPackageJson -> "React Native / JS project"
                hasIndexHtml -> "Web / HTML / PWA project"
                else -> "General archive"
              }
              print("ZIP Audit: ${targetZip.name} ($entryCount entries, ${formatSize(targetZip.length())})", TerminalLineKind.INFO)
              print("Detected: $kind" + (appId?.let { " • applicationId=$it" } ?: ""), TerminalLineKind.OUTPUT)
              if (hasGradle) {
                print(
                  "Checks: settings.gradle=${if (hasSettingsGradle) "OK" else "MISSING"}  gradlew=${if (hasGradlew) "OK" else "MISSING"}  Manifest=${if (hasManifest) "OK" else "MISSING"}  google-services.json=${if (hasGoogleServices) "PRESENT" else "none"}",
                  if (hasSettingsGradle && hasManifest) TerminalLineKind.SUCCESS else TerminalLineKind.WARN,
                )
              }

              // Generate ready-to-run build scripts right inside the VM sandbox!
              val buildDir = workspaceManager.resolveSafeFile(instance.id, "/home/user", "apk-build-$stem")
              if (buildDir != null) {
                buildDir.mkdirs()
                val localScript = when {
                  hasPubspec -> """
                    #!/usr/bin/env bash
                    set -euo pipefail
                    unzip -o "${targetZip.name}" -d src && cd src
                    flutter pub get
                    flutter build apk --debug
                  """.trimIndent()
                  hasPackageJson -> """
                    #!/usr/bin/env bash
                    set -euo pipefail
                    unzip -o "${targetZip.name}" -d src && cd src
                    npm install
                    npx expo export --platform android || (cd android && ./gradlew assembleDebug)
                  """.trimIndent()
                  else -> """
                    #!/usr/bin/env bash
                    set -euo pipefail
                    unzip -o "${targetZip.name}" -d src && cd src
                    chmod +x ./gradlew || true
                    ./gradlew :app:assembleDebug --no-daemon
                    echo "APK output: app/build/outputs/apk/debug/"
                  """.trimIndent()
                }
                File(buildDir, "build-apk-local.sh").writeText(localScript + "\n", Charsets.UTF_8)
                val wfDir = File(buildDir, ".github/workflows").apply { mkdirs() }
                val workflow = """
                  name: Build Debug APK
                  on: [workflow_dispatch, push]
                  jobs:
                    build:
                      runs-on: ubuntu-latest
                      steps:
                        - uses: actions/checkout@v4
                        - uses: actions/setup-java@v4
                          with:
                            distribution: temurin
                            java-version: '21'
                        - uses: android-actions/setup-android@v3
                        - run: chmod +x ./gradlew && ./gradlew :app:assembleDebug --no-daemon
                        - uses: actions/upload-artifact@v4
                          with:
                            name: app-debug-apk
                            path: app/build/outputs/apk/debug/*.apk
                """.trimIndent()
                File(wfDir, "build-apk.yml").writeText(workflow + "\n", Charsets.UTF_8)
                fsChanged = true
                print("Generated build scripts in /home/user/apk-build-$stem/ (build-apk-local.sh + .github/workflows/build-apk.yml).", TerminalLineKind.SUCCESS)
              }

              print("Honest limit: Android sandboxes cannot bundle JDK + AAPT2 compilers locally inside the app.", TerminalLineKind.WARN)
              print("To compile a real installable .apk right now:", TerminalLineKind.INFO)
              print("  1) Open ZIP→APK Lab and tap 'Compile ZIP → APK on GitHub' (real cloud APK in ~3 min).", TerminalLineKind.SUCCESS)
              print("  2) Or copy /home/user/apk-build-$stem/build-apk-local.sh into Termux / PRoot Ubuntu / Linux PC.", TerminalLineKind.OUTPUT)
            }
          }.onFailure {
            print("zip2apk error: ${it.message}", TerminalLineKind.ERROR)
          }
        }
      }

      "calc" -> {
        val expr = args.joinToString(" ").trim()
        if (expr.isEmpty()) {
          print("usage: calc <expression>  (e.g. calc (24 * 12) + sqrt(144))", TerminalLineKind.WARN)
        } else {
          runCatching { evalSimpleMath(expr) }
            .onSuccess { res -> print("$expr = $res", TerminalLineKind.SUCCESS) }
            .onFailure { print("calc error: ${it.message}", TerminalLineKind.ERROR) }
        }
      }

      "base64" -> {
        val decode = args.any { it == "-d" || it == "--decode" }
        val payload = args.filterNot { it == "-d" || it == "--decode" || it == "-e" }.joinToString(" ")
        if (payload.isEmpty()) {
          print("usage: base64 [-d] <text>", TerminalLineKind.WARN)
        } else {
          runCatching {
            if (decode) String(Base64.decode(payload, Base64.DEFAULT), Charsets.UTF_8)
            else Base64.encodeToString(payload.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
          }.onSuccess { print(it) }.onFailure { print("base64 error: invalid input", TerminalLineKind.ERROR) }
        }
      }

      "ps" -> {
        val rt = Runtime.getRuntime()
        val jvmUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
        val jvmMaxMb = rt.maxMemory() / (1024L * 1024L)
        print("PID   PROFILE    STATE    MEM/QUOTA        NAME", TerminalLineKind.INFO)
        print("1001  ${instance.profile.shortLabel.padEnd(9)}  ACTIVE   ${jvmUsedMb}M/${instance.ramLimitMb}M   ${instance.name}")
        print("Host JVM Heap: ${jvmUsedMb} MB / ${jvmMaxMb} MB  •  Active threads: ${Thread.activeCount()}")
      }

      "ifconfig", "ip" -> {
        val ifaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList().orEmpty() }.getOrDefault(emptyList())
        if (offlineMode || instance.networkIsolated) {
          print("Sandbox Firewall: LOCKED (${if (offlineMode) "Global Offline Mode ON" else "VM Network Isolation ON"})", TerminalLineKind.WARN)
        } else {
          print("Sandbox Firewall: App Policy Open", TerminalLineKind.INFO)
        }
        if (ifaces.isEmpty()) {
          print("No interfaces enumerated.")
        } else {
          ifaces.take(8).forEach { ni ->
            val addrs = ni.inetAddresses.toList().joinToString(", ") { it.hostAddress.orEmpty().substringBefore('%') }
            val state = if (ni.isUp) "UP" else "DOWN"
            print("${ni.name.padEnd(8)} $state  ${addrs.ifBlank { "(no IP)" }}")
          }
        }
      }

      "chmod" -> {
        print("chmod: sandbox storage uses private Android file permissions (simulated success).", TerminalLineKind.INFO)
      }

      "#!/usr/bin/env", "#!/bin/bash", "#!/bin/sh" -> {
        print("Shebang detected — this is a Linux/Termux shell script, not a built-in sandbox command.", TerminalLineKind.WARN)
        print("Use 'run <script.sh>' for sandbox scripts, or 'zip2apk' for ZIP → APK tasks. Run build-apk-local.sh in Termux/Linux PC.", TerminalLineKind.INFO)
      }

      "bash", "sh" -> {
        val scriptArg = args.firstOrNull()
        if (scriptArg != null && workspaceManager.resolveSafeFile(instance.id, nextCwd, scriptArg)?.isFile == true) {
          print("Tip: Inside this built-in sandbox, use 'run $scriptArg' to execute sandbox scripts.", TerminalLineKind.INFO)
        } else {
          print("$cmd: full GNU bash/sh is not bundled inside this Android sandbox. Use 'help' or 'zip2apk', or run build-apk-local.sh in Termux / Linux PC.", TerminalLineKind.WARN)
        }
      }

      "pkg", "apt", "apt-get", "gradle", "./gradlew", "gradlew", "keytool", "java", "javac", "flutter", "npm", "npx", "sdkmanager" -> {
        print("'$cmd' is an external compiler/package tool not bundled inside Android's isolated sandbox.", TerminalLineKind.WARN)
        print("To compile a real .apk: use APK Lab → 'Compile ZIP → APK on GitHub', or run build-apk-local.sh inside Termux / PRoot Ubuntu / Linux PC.", TerminalLineKind.INFO)
      }

      else -> {
        print("$cmd: command not found in built-in sandbox. Type 'help' to see real supported commands.", TerminalLineKind.ERROR)
      }
    }

    // Apply pipeline filtering if requested
    if (pipeFilter != null && out.isNotEmpty() && out.none { it.kind == TerminalLineKind.ERROR }) {
      val pTokens = tokenize(pipeFilter)
      val pCmd = pTokens.firstOrNull()?.lowercase(Locale.US)
      val pArgs = pTokens.drop(1)
      when (pCmd) {
        "grep" -> {
          val needle = pArgs.firstOrNull().orEmpty()
          val filtered = out.filter { it.text.contains(needle, ignoreCase = true) }
          out.clear()
          if (filtered.isEmpty()) print("(pipe grep: 0 matches)", TerminalLineKind.INFO) else out.addAll(filtered)
        }
        "head" -> {
          val n = pArgs.firstOrNull()?.toIntOrNull()?.coerceIn(1, 100) ?: 10
          val sliced = out.take(n)
          out.clear()
          out.addAll(sliced)
        }
        "tail" -> {
          val n = pArgs.firstOrNull()?.toIntOrNull()?.coerceIn(1, 100) ?: 10
          val sliced = out.takeLast(n)
          out.clear()
          out.addAll(sliced)
        }
        "wc" -> {
          val lineCount = out.size
          val wordCount = out.sumOf { it.text.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
          out.clear()
          print("$lineCount lines  $wordCount words")
        }
        "sort" -> {
          val sorted = out.map { it.text }.sorted().map { line(it, TerminalLineKind.OUTPUT) }
          out.clear()
          out.addAll(sorted)
        }
      }
    }

    // Apply redirection if requested
    if (redirectTarget != null && out.isNotEmpty() && out.none { it.kind == TerminalLineKind.ERROR }) {
      val dest = workspaceManager.resolveSafeFile(instance.id, nextCwd, redirectTarget)
      if (dest == null) {
        out.clear()
        print("redirect: blocked outside sandbox: $redirectTarget", TerminalLineKind.ERROR)
      } else {
        dest.parentFile?.mkdirs()
        val payload = out.joinToString("\n") { it.text } + "\n"
        if (redirectAppend) dest.appendText(payload, Charsets.UTF_8)
        else dest.writeText(payload, Charsets.UTF_8)
        fsChanged = true
        out.clear()
        print("Wrote to ${workspaceManager.toVirtualPath(instance.id, dest)}", TerminalLineKind.SUCCESS)
      }
    }

    val finalLines = if (clearScreen) {
      emptyList()
    } else {
      (baseLines + out).takeLast(400)
    }

    return CommandExecutionOutcome(
      updatedSession = session.copy(
        cwd = nextCwd,
        env = nextEnv,
        commandHistory = newHistory,
        lines = finalLines,
      ),
      filesystemChanged = fsChanged,
      snapshotRequested = snapshotReq,
      resetRequested = resetReq,
    )
  }

  private fun evalSimpleMath(raw: String): String {
    var pos = -1
    var ch = 0
    fun nextChar() {
      ch = if (++pos < raw.length) raw[pos].code else -1
    }
    fun eat(c: Int): Boolean {
      while (ch == ' '.code) nextChar()
      if (ch == c) {
        nextChar()
        return true
      }
      return false
    }
    lateinit var parseExpr: () -> Double
    lateinit var parseTerm: () -> Double
    lateinit var parsePower: () -> Double
    lateinit var parseFactor: () -> Double
    parseFactor = {
      if (eat('+'.code)) parseFactor()
      else if (eat('-'.code)) -parseFactor()
      else {
        var x: Double
        val start = pos
        if (eat('('.code)) {
          x = parseExpr()
          if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
        } else if (ch in '0'.code..'9'.code || ch == '.'.code) {
          while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
          x = raw.substring(start, pos).toDouble()
        } else if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) {
          while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) nextChar()
          val fn = raw.substring(start, pos).lowercase(Locale.US)
          x = when (fn) {
            "pi" -> PI
            "e" -> Math.E
            else -> {
              val arg = parseFactor()
              when (fn) {
                "sqrt" -> sqrt(arg)
                "sin" -> sin(arg)
                "cos" -> cos(arg)
                "tan" -> tan(arg)
                "abs" -> abs(arg)
                "ln" -> ln(arg)
                "log" -> log10(arg)
                "exp" -> exp(arg)
                else -> throw IllegalArgumentException("Unknown function: $fn")
              }
            }
          }
        } else {
          throw IllegalArgumentException("Unexpected symbol")
        }
        x
      }
    }
    parsePower = {
      var x = parseFactor()
      if (eat('^'.code)) x = x.pow(parsePower())
      x
    }
    parseTerm = {
      var x = parsePower()
      while (true) {
        when {
          eat('*'.code) -> x *= parsePower()
          eat('/'.code) -> x /= parsePower()
          eat('%'.code) -> x %= parsePower()
          else -> break
        }
      }
      x
    }
    parseExpr = {
      var x = parseTerm()
      while (true) {
        when {
          eat('+'.code) -> x += parseTerm()
          eat('-'.code) -> x -= parseTerm()
          else -> break
        }
      }
      x
    }
    nextChar()
    val result = parseExpr()
    while (ch == ' '.code) nextChar()
    if (pos < raw.length) throw IllegalArgumentException("Unexpected trailing text")
    val rounded = result.toLong()
    return if (abs(result - rounded) < 1e-9) rounded.toString()
    else String.format(Locale.US, "%.6f", result).trimEnd('0').trimEnd('.')
  }

  private fun tokenize(input: String): List<String> {
    val result = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes: Char? = null
    for (ch in input) {
      when {
        inQuotes != null && ch == inQuotes -> inQuotes = null
        inQuotes == null && (ch == '"' || ch == '\'') -> inQuotes = ch
        inQuotes == null && ch.isWhitespace() -> {
          if (current.isNotEmpty()) {
            result.add(current.toString())
            current.clear()
          }
        }
        else -> current.append(ch)
      }
    }
    if (current.isNotEmpty()) result.add(current.toString())
    return result
  }

  private fun expandEnv(input: String, env: Map<String, String>): String {
    var text = input
    env.forEach { (k, v) -> text = text.replace("$$k", v) }
    return text
  }

  private fun buildTree(dir: File, prefix: String, out: MutableList<String>, depth: Int) {
    if (depth > 4 || out.size >= 80) return
    val children = dir.listFiles().orEmpty().sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name })
    children.forEachIndexed { i, child ->
      val last = i == children.lastIndex
      val branch = if (last) "└── " else "├── "
      out.add("$prefix$branch${child.name}${if (child.isDirectory) "/" else ""}")
      if (child.isDirectory) {
        buildTree(child, prefix + if (last) "    " else "│   ", out, depth + 1)
      }
    }
  }

  private fun readBoundedBytes(input: java.io.InputStream, maxBytes: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(4096)
    var total = 0
    while (total < maxBytes) {
      val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
      if (read <= 0) break
      out.write(buf, 0, read)
      total += read
    }
    return out.toByteArray()
  }

  private fun hashFile(file: File, algo: String): String {
    val md = MessageDigest.getInstance(algo)
    FileInputStream(file).use { fis ->
      val buf = ByteArray(8192)
      while (true) {
        val r = fis.read(buf)
        if (r <= 0) break
        md.update(buf, 0, r)
      }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
  }

  private fun formatSize(bytes: Long): String {
    if (bytes < 1024L) return "${bytes}B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1fK", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1fM", mb)
    return String.format(Locale.US, "%.2fG", mb / 1024.0)
  }

  private fun line(text: String, kind: TerminalLineKind): TerminalLine = TerminalLine(
    id = nextLineId++,
    text = text,
    kind = kind,
  )
}
