package com.example.core.vm

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class VmProfileType(
  val label: String,
  val shortLabel: String,
  val hostname: String,
  val defaultPromptUser: String,
  val defaultRamMb: Int,
  val defaultStorageMb: Int,
) {
  LINUX(
    label = "Linux Shell Sandbox",
    shortLabel = "Linux",
    hostname = "linux-box",
    defaultPromptUser = "user",
    defaultRamMb = 1024,
    defaultStorageMb = 256,
  ),
  ANDROID(
    label = "Android Safe Sandbox",
    shortLabel = "Android",
    hostname = "android-box",
    defaultPromptUser = "shell",
    defaultRamMb = 1024,
    defaultStorageMb = 256,
  ),
  WINDOWS(
    label = "Windows Prompt Sandbox",
    shortLabel = "Windows",
    hostname = "win-box",
    defaultPromptUser = "User",
    defaultRamMb = 1024,
    defaultStorageMb = 256,
  ),
  SCRATCH(
    label = "Custom Scratch Workspace",
    shortLabel = "Scratch",
    hostname = "scratch-vm",
    defaultPromptUser = "tester",
    defaultRamMb = 512,
    defaultStorageMb = 128,
  ),
}

data class VmInstance(
  val id: String,
  val name: String,
  val profile: VmProfileType,
  val createdAt: Long,
  val lastBootedAt: Long?,
  val isRunning: Boolean,
  val ramLimitMb: Int,
  val storageLimitMb: Int,
  val networkIsolated: Boolean,
  val diskUsedBytes: Long = 0L,
  val fileCount: Int = 0,
  val snapshotCount: Int = 0,
)

data class VmSnapshotInfo(
  val id: String,
  val vmId: String,
  val label: String,
  val createdAt: Long,
  val sizeBytes: Long,
  val fileName: String,
)

data class VmFsEntry(
  val virtualPath: String,
  val name: String,
  val isDirectory: Boolean,
  val sizeBytes: Long,
  val lastModified: Long,
)

data class VmFileInspection(
  val virtualPath: String,
  val fileName: String,
  val sizeBytes: Long,
  val sha256: String,
  val detectedType: String,
  val isArchive: Boolean,
  val archiveEntryCount: Int,
  val archiveHighlights: List<String>,
  val textPreview: String?,
)

class VmWorkspaceManager(private val context: Context) {

  private val rootDir: File
    get() = File(context.filesDir, "vm_workspaces").apply { mkdirs() }

  private val snapshotsRoot: File
    get() = File(context.filesDir, "vm_snapshots").apply { mkdirs() }

  private val registryFile: File
    get() = File(rootDir, "registry.json")

  fun fsRoot(vmId: String): File = File(File(rootDir, sanitizeId(vmId)), "fs").apply { mkdirs() }

  private fun vmSnapshotsDir(vmId: String): File = File(snapshotsRoot, sanitizeId(vmId)).apply { mkdirs() }

  private fun sanitizeId(raw: String): String = raw.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "default" }

  suspend fun loadInstances(): List<VmInstance> = withContext(Dispatchers.IO) {
    val rawList = readRegistryLocked()
    if (rawList.isEmpty()) {
      val starters = listOf(
        createStarterInstance("vm_linux_default", "Linux Test Box", VmProfileType.LINUX, true),
        createStarterInstance("vm_android_default", "Android Safe Box", VmProfileType.ANDROID, true),
        createStarterInstance("vm_windows_default", "Windows Prompt Box", VmProfileType.WINDOWS, true),
      )
      writeRegistryLocked(starters)
      starters.map { decorateWithStats(it) }
    } else {
      rawList.map { decorateWithStats(it) }
    }
  }

  suspend fun createInstance(
    name: String,
    profile: VmProfileType,
    ramLimitMb: Int,
    storageLimitMb: Int,
    networkIsolated: Boolean,
  ): VmInstance = withContext(Dispatchers.IO) {
    val id = "vm_${profile.name.lowercase(Locale.US)}_${UUID.randomUUID().toString().take(8)}"
    val cleanName = name.trim().ifBlank { "${profile.shortLabel} Sandbox" }.take(32)
    val now = System.currentTimeMillis()
    val instance = VmInstance(
      id = id,
      name = cleanName,
      profile = profile,
      createdAt = now,
      lastBootedAt = null,
      isRunning = false,
      ramLimitMb = ramLimitMb.coerceIn(256, 4096),
      storageLimitMb = storageLimitMb.coerceIn(64, 1024),
      networkIsolated = networkIsolated,
    )
    seedInitialFilesystem(instance)
    val list = readRegistryLocked().toMutableList()
    list.add(instance)
    writeRegistryLocked(list)
    decorateWithStats(instance)
  }

  suspend fun setRunning(vmId: String, running: Boolean): VmInstance? = withContext(Dispatchers.IO) {
    val list = readRegistryLocked().toMutableList()
    val idx = list.indexOfFirst { it.id == vmId }
    if (idx < 0) return@withContext null
    val updated = list[idx].copy(
      isRunning = running,
      lastBootedAt = if (running) System.currentTimeMillis() else list[idx].lastBootedAt,
    )
    list[idx] = updated
    writeRegistryLocked(list)
    seedInitialFilesystem(updated)
    decorateWithStats(updated)
  }

  suspend fun toggleNetworkIsolation(vmId: String, isolated: Boolean): VmInstance? = withContext(Dispatchers.IO) {
    val list = readRegistryLocked().toMutableList()
    val idx = list.indexOfFirst { it.id == vmId }
    if (idx < 0) return@withContext null
    val updated = list[idx].copy(networkIsolated = isolated)
    list[idx] = updated
    writeRegistryLocked(list)
    decorateWithStats(updated)
  }

  suspend fun cloneInstance(sourceVmId: String): VmInstance? = withContext(Dispatchers.IO) {
    val list = readRegistryLocked().toMutableList()
    val source = list.firstOrNull { it.id == sourceVmId } ?: return@withContext null
    val newId = "vm_${source.profile.name.lowercase(Locale.US)}_${UUID.randomUUID().toString().take(8)}"
    val cloned = source.copy(
      id = newId,
      name = "${source.name} (Copy)".take(32),
      createdAt = System.currentTimeMillis(),
      lastBootedAt = null,
      isRunning = false,
    )
    val srcFs = fsRoot(source.id)
    val dstFs = fsRoot(cloned.id)
    runCatching { srcFs.copyRecursively(dstFs, overwrite = true) }
    list.add(cloned)
    writeRegistryLocked(list)
    decorateWithStats(cloned)
  }

  suspend fun deleteInstance(vmId: String): Boolean = withContext(Dispatchers.IO) {
    val list = readRegistryLocked().toMutableList()
    val removed = list.removeAll { it.id == vmId }
    if (removed) {
      writeRegistryLocked(list)
      runCatching { File(rootDir, sanitizeId(vmId)).deleteRecursively() }
      runCatching { vmSnapshotsDir(vmId).deleteRecursively() }
    }
    removed
  }

  suspend fun resetFilesystem(vmId: String): VmInstance? = withContext(Dispatchers.IO) {
    val instance = readRegistryLocked().firstOrNull { it.id == vmId } ?: return@withContext null
    val fs = fsRoot(vmId)
    fs.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
    seedInitialFilesystem(instance)
    decorateWithStats(instance)
  }

  fun resolveSafeFile(vmId: String, cwd: String, rawPath: String): File? {
    val root = fsRoot(vmId).canonicalFile
    val normalizedVirtual = normalizeVirtualPath(cwd, rawPath)
    val rel = normalizedVirtual.removePrefix("/")
    val target = if (rel.isEmpty()) root else File(root, rel)
    val canonical = runCatching { target.canonicalFile }.getOrNull() ?: return null
    val rootPath = root.path
    return if (canonical.path == rootPath || canonical.path.startsWith("$rootPath${File.separator}")) {
      canonical
    } else {
      null
    }
  }

  fun toVirtualPath(vmId: String, file: File): String {
    val rootPath = fsRoot(vmId).canonicalPath
    val targetPath = runCatching { file.canonicalPath }.getOrDefault(file.path)
    if (targetPath == rootPath) return "/"
    if (!targetPath.startsWith("$rootPath${File.separator}")) return "/"
    return "/" + targetPath.removePrefix("$rootPath${File.separator}").replace(File.separatorChar, '/')
  }

  fun normalizeVirtualPath(cwd: String, rawPath: String): String {
    val cleanedRaw = rawPath.trim().replace('\\', '/')
      .replace(Regex("^[a-zA-Z]:"), "")
    val base = when {
      cleanedRaw.isEmpty() -> cwd
      cleanedRaw.startsWith("/") -> cleanedRaw
      cleanedRaw == "~" -> "/home/user"
      cleanedRaw.startsWith("~/") -> "/home/user/${cleanedRaw.removePrefix("~/")}"
      else -> "${cwd.trimEnd('/')}/$cleanedRaw"
    }
    val parts = ArrayDeque<String>()
    base.split('/').forEach { segment ->
      when (segment) {
        "", "." -> Unit
        ".." -> if (parts.isNotEmpty()) parts.removeLast()
        else -> parts.addLast(segment)
      }
    }
    return if (parts.isEmpty()) "/" else "/" + parts.joinToString("/")
  }

  suspend fun listDirectory(vmId: String, virtualPath: String): List<VmFsEntry> = withContext(Dispatchers.IO) {
    val dir = resolveSafeFile(vmId, "/", virtualPath) ?: return@withContext emptyList()
    if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
    dir.listFiles().orEmpty()
      .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase(Locale.US) })
      .map { f ->
        VmFsEntry(
          virtualPath = toVirtualPath(vmId, f),
          name = f.name,
          isDirectory = f.isDirectory,
          sizeBytes = if (f.isDirectory) 0L else f.length(),
          lastModified = f.lastModified(),
        )
      }
  }

  suspend fun importUriIntoVm(
    vmId: String,
    uri: Uri,
    targetFolder: String = "/storage/imports",
  ): Result<VmFileInspection> = withContext(Dispatchers.IO) {
    runCatching {
      val displayName = queryDisplayName(uri)
        .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        .ifBlank { "imported_file_${System.currentTimeMillis()}" }
        .take(80)
      val lower = displayName.lowercase(Locale.US)
      val destVirtualDir = if (lower.endsWith(".apk") || lower.endsWith(".apks") || lower.endsWith(".xapk")) {
        "/apps"
      } else {
        targetFolder
      }
      val dir = resolveSafeFile(vmId, "/", destVirtualDir)
        ?: throw IllegalStateException("Invalid workspace folder.")
      dir.mkdirs()
      val outFile = File(dir, displayName)
      val maxBytes = 25L * 1024L * 1024L
      var total = 0L
      val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("Unable to read selected file.")
      input.use { src ->
        FileOutputStream(outFile).use { dst ->
          val buffer = ByteArray(8192)
          while (true) {
            val read = src.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
              runCatching { outFile.delete() }
              throw IllegalStateException("File exceeds 25 MB sandbox import limit.")
            }
            dst.write(buffer, 0, read)
          }
        }
      }
      inspectFileInternal(vmId, outFile)
    }
  }

  suspend fun copyFileIntoVm(
    vmId: String,
    sourceFile: File,
    targetName: String? = null,
    targetFolder: String = "/apps",
  ): Result<VmFileInspection> = withContext(Dispatchers.IO) {
    runCatching {
      require(sourceFile.isFile && sourceFile.length() > 0L) {
        "Source project file is missing or empty."
      }
      val safeName = (targetName ?: sourceFile.name)
        .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        .ifBlank { "project_${System.currentTimeMillis()}.zip" }
        .take(80)
      val dir = resolveSafeFile(vmId, "/", targetFolder)
        ?: throw IllegalStateException("Invalid workspace folder.")
      dir.mkdirs()
      val outFile = File(dir, safeName)
      val maxBytes = 50L * 1024L * 1024L
      require(sourceFile.length() <= maxBytes) {
        "Project exceeds 50 MB VM import limit."
      }
      sourceFile.copyTo(outFile, overwrite = true)
      inspectFileInternal(vmId, outFile)
    }
  }

  suspend fun inspectVirtualFile(vmId: String, cwd: String, rawPath: String): Result<VmFileInspection> =
    withContext(Dispatchers.IO) {
      runCatching {
        val file = resolveSafeFile(vmId, cwd, rawPath)
          ?: throw IllegalStateException("Path blocked: outside isolated VM storage.")
        if (!file.exists()) throw IllegalStateException("File not found: $rawPath")
        if (file.isDirectory) throw IllegalStateException("Path is a directory: $rawPath")
        inspectFileInternal(vmId, file)
      }
    }

  suspend fun createSnapshot(vmId: String, customLabel: String = ""): Result<VmSnapshotInfo> =
    withContext(Dispatchers.IO) {
      runCatching {
        val fs = fsRoot(vmId)
        val snapId = "snap_${System.currentTimeMillis()}"
        val fileName = "$snapId.zip"
        val outFile = File(vmSnapshotsDir(vmId), fileName)
        val label = customLabel.trim().ifBlank { "Snapshot ${fileName.takeLast(8).removeSuffix(".zip")}" }.take(40)
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
          zipDirRecursive(fs, fs, zos)
        }
        val info = VmSnapshotInfo(
          id = snapId,
          vmId = vmId,
          label = label,
          createdAt = System.currentTimeMillis(),
          sizeBytes = outFile.length(),
          fileName = fileName,
        )
        val meta = File(vmSnapshotsDir(vmId), "$snapId.meta")
        meta.writeText(label, Charsets.UTF_8)
        info
      }
    }

  suspend fun listSnapshots(vmId: String): List<VmSnapshotInfo> = withContext(Dispatchers.IO) {
    val dir = vmSnapshotsDir(vmId)
    dir.listFiles().orEmpty()
      .filter { it.isFile && it.name.endsWith(".zip") }
      .sortedByDescending { it.lastModified() }
      .map { f ->
        val snapId = f.name.removeSuffix(".zip")
        val meta = File(dir, "$snapId.meta")
        val label = if (meta.exists()) runCatching { meta.readText(Charsets.UTF_8).trim() }.getOrDefault(snapId) else snapId
        VmSnapshotInfo(
          id = snapId,
          vmId = vmId,
          label = label.ifBlank { snapId },
          createdAt = f.lastModified(),
          sizeBytes = f.length(),
          fileName = f.name,
        )
      }
  }

  suspend fun restoreSnapshot(vmId: String, snapshotId: String): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      val safeSnap = sanitizeId(snapshotId)
      val zipFile = File(vmSnapshotsDir(vmId), "$safeSnap.zip")
      if (!zipFile.exists()) throw IllegalStateException("Snapshot file missing.")
      val fs = fsRoot(vmId).canonicalFile
      fs.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
      var restoredCount = 0
      val rootPrefix = fs.path + File.separator
      ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
        var entry: ZipEntry? = zis.nextEntry
        while (entry != null) {
          val dest = File(fs, entry.name).canonicalFile
          if (!dest.path.startsWith(rootPrefix) && dest.path != fs.path) {
            throw SecurityException("Blocked unsafe zip entry path.")
          }
          if (entry.isDirectory) {
            dest.mkdirs()
          } else {
            dest.parentFile?.mkdirs()
            FileOutputStream(dest).use { out -> zis.copyTo(out) }
            restoredCount++
          }
          zis.closeEntry()
          entry = zis.nextEntry
        }
      }
      restoredCount
    }
  }

  suspend fun deleteSnapshot(vmId: String, snapshotId: String): Boolean = withContext(Dispatchers.IO) {
    val safeSnap = sanitizeId(snapshotId)
    val dir = vmSnapshotsDir(vmId)
    val z = File(dir, "$safeSnap.zip")
    val m = File(dir, "$safeSnap.meta")
    runCatching { m.delete() }
    runCatching { z.delete() }.getOrDefault(false)
  }

  private fun inspectFileInternal(vmId: String, file: File): VmFileInspection {
    val bytesLen = file.length()
    val header = ByteArray(16)
    val headerRead = runCatching {
      FileInputStream(file).use { it.read(header) }
    }.getOrDefault(0).coerceAtLeast(0)
    val magic = header.copyOf(headerRead)

    val sha256 = sha256OfFile(file)
    val lowerName = file.name.lowercase(Locale.US)
    val isZipMagic = magic.size >= 4 && magic[0] == 0x50.toByte() && magic[1] == 0x4B.toByte()
    val detectedType = when {
      isZipMagic && lowerName.endsWith(".apk") -> "Android Package (APK / ZIP)"
      isZipMagic -> "ZIP Archive"
      magic.size >= 4 && magic[0] == 0x7F.toByte() && magic[1] == 'E'.code.toByte() -> "ELF Native Binary"
      magic.size >= 4 && magic[0] == 'd'.code.toByte() && magic[1] == 'e'.code.toByte() && magic[2] == 'x'.code.toByte() -> "Android DEX Bytecode"
      magic.size >= 4 && magic[0] == 0x89.toByte() && magic[1] == 'P'.code.toByte() -> "PNG Image"
      magic.size >= 4 && magic[0] == '%'.code.toByte() && magic[1] == 'P'.code.toByte() -> "PDF Document"
      magic.size >= 6 && String(magic.copyOf(6), Charsets.US_ASCII) == "SQLite" -> "SQLite Database"
      lowerName.endsWith(".sh") || lowerName.endsWith(".txt") || lowerName.endsWith(".md") ||
        lowerName.endsWith(".json") || lowerName.endsWith(".xml") || lowerName.endsWith(".log") ||
        lowerName.endsWith(".bat") -> "Text / Script File"
      else -> "Binary / Data File"
    }

    var entryCount = 0
    val highlights = mutableListOf<String>()
    if (isZipMagic) {
      runCatching {
        ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zis ->
          var e = zis.nextEntry
          while (e != null && entryCount < 2000) {
            entryCount++
            val name = e.name
            val interesting = name == "AndroidManifest.xml" ||
              name.endsWith(".dex") ||
              name.endsWith(".so") ||
              name.endsWith(".apk") ||
              name.startsWith("META-INF/") && name.endsWith(".RSA") ||
              highlights.size < 10
            if (interesting && highlights.size < 14) {
              highlights.add(name)
            }
            zis.closeEntry()
            e = zis.nextEntry
          }
        }
      }
    }

    val textPreview = if (!isZipMagic && bytesLen <= 64_000 && (detectedType.startsWith("Text") || isMostlyText(magic))) {
      runCatching { file.readText(Charsets.UTF_8).take(1200) }.getOrNull()
    } else null

    return VmFileInspection(
      virtualPath = toVirtualPath(vmId, file),
      fileName = file.name,
      sizeBytes = bytesLen,
      sha256 = sha256,
      detectedType = detectedType,
      isArchive = isZipMagic,
      archiveEntryCount = entryCount,
      archiveHighlights = highlights,
      textPreview = textPreview,
    )
  }

  private fun isMostlyText(bytes: ByteArray): Boolean {
    if (bytes.isEmpty()) return true
    return bytes.all { b ->
      val v = b.toInt() and 0xFF
      v == 9 || v == 10 || v == 13 || v in 32..126
    }
  }

  private fun sha256OfFile(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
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

  private fun zipDirRecursive(root: File, current: File, zos: ZipOutputStream) {
    current.listFiles()?.forEach { f ->
      val rel = f.relativeTo(root).path.replace(File.separatorChar, '/')
      if (f.isDirectory) {
        val entryName = if (rel.endsWith("/")) rel else "$rel/"
        zos.putNextEntry(ZipEntry(entryName))
        zos.closeEntry()
        zipDirRecursive(root, f, zos)
      } else {
        zos.putNextEntry(ZipEntry(rel))
        FileInputStream(f).use { it.copyTo(zos) }
        zos.closeEntry()
      }
    }
  }

  private fun createStarterInstance(
    id: String,
    name: String,
    profile: VmProfileType,
    networkIsolated: Boolean,
  ): VmInstance {
    val inst = VmInstance(
      id = id,
      name = name,
      profile = profile,
      createdAt = System.currentTimeMillis(),
      lastBootedAt = null,
      isRunning = false,
      ramLimitMb = profile.defaultRamMb,
      storageLimitMb = profile.defaultStorageMb,
      networkIsolated = networkIsolated,
    )
    seedInitialFilesystem(inst)
    return inst
  }

  private fun seedInitialFilesystem(instance: VmInstance) {
    val root = fsRoot(instance.id)
    listOf("home/user", "etc", "tmp", "storage/imports", "apps").forEach { rel ->
      File(root, rel).mkdirs()
    }
    val readme = File(root, "home/user/README.txt")
    if (!readme.exists()) {
      val content = buildString {
        appendLine("Welcome to ${instance.name} (${instance.profile.label})")
        appendLine("--------------------------------------------------")
        appendLine("This is a real, isolated in-app sandbox stored inside:")
        appendLine("  app private filesDir/vm_workspaces/${instance.id}/fs/")
        appendLine()
        appendLine("Try these commands:")
        appendLine("  help           Show all real supported commands")
        appendLine("  ls -la         List files in this isolated sandbox")
        appendLine("  free -h        Show real device RAM metrics")
        appendLine("  df -h          Show real device storage metrics")
        appendLine("  dryrun         Preview app cache cleanup without deleting")
        appendLine("  inspect <file> Inspect SHA-256, header & ZIP/APK contents")
        appendLine()
        appendLine("Note: Android blocks non-root apps from running a real")
        appendLine("OS kernel hypervisor. Use the Full OS Setup Kits tab for")
        appendLine("external guest OSes (Shelter, Termux, AVF, Winlator, QEMU).")
      }
      readme.writeText(content, Charsets.UTF_8)
    }
    val demoScript = File(root, "home/user/check.sh")
    if (!demoScript.exists()) {
      demoScript.writeText(
        "uname -a\nfree -h\ndf -h\ndryrun\n",
        Charsets.UTF_8,
      )
    }
    val hosts = File(root, "etc/sandbox.conf")
    if (!hosts.exists()) {
      hosts.writeText(
        "NAME=${instance.name}\nPROFILE=${instance.profile.name}\nNETWORK_ISOLATED=${instance.networkIsolated}\n",
        Charsets.UTF_8,
      )
    }
  }

  private fun decorateWithStats(instance: VmInstance): VmInstance {
    val (count, bytes) = measureDir(fsRoot(instance.id))
    val snaps = vmSnapshotsDir(instance.id).listFiles()?.count { it.isFile && it.name.endsWith(".zip") } ?: 0
    return instance.copy(
      diskUsedBytes = bytes,
      fileCount = count,
      snapshotCount = snaps,
    )
  }

  private fun measureDir(dir: File): Pair<Int, Long> {
    if (!dir.exists()) return 0 to 0L
    var count = 0
    var bytes = 0L
    dir.listFiles()?.forEach { f ->
      if (f.isDirectory) {
        val (c, b) = measureDir(f)
        count += c
        bytes += b
      } else {
        count++
        bytes += f.length()
      }
    }
    return count to bytes
  }

  private fun queryDisplayName(uri: Uri): String {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "import.bin"
  }

  private fun readRegistryLocked(): List<VmInstance> {
    if (!registryFile.exists()) return emptyList()
    return runCatching {
      val arr = JSONArray(registryFile.readText(Charsets.UTF_8))
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val profileName = o.optString("profile", VmProfileType.LINUX.name)
          val profile = VmProfileType.entries.firstOrNull { it.name == profileName } ?: VmProfileType.LINUX
          add(
            VmInstance(
              id = o.getString("id"),
              name = o.getString("name"),
              profile = profile,
              createdAt = o.optLong("createdAt", System.currentTimeMillis()),
              lastBootedAt = if (o.has("lastBootedAt") && !o.isNull("lastBootedAt")) o.getLong("lastBootedAt") else null,
              isRunning = o.optBoolean("isRunning", false),
              ramLimitMb = o.optInt("ramLimitMb", profile.defaultRamMb),
              storageLimitMb = o.optInt("storageLimitMb", profile.defaultStorageMb),
              networkIsolated = o.optBoolean("networkIsolated", true),
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun writeRegistryLocked(list: List<VmInstance>) {
    val arr = JSONArray()
    list.forEach { inst ->
      arr.put(
        JSONObject().apply {
          put("id", inst.id)
          put("name", inst.name)
          put("profile", inst.profile.name)
          put("createdAt", inst.createdAt)
          if (inst.lastBootedAt != null) put("lastBootedAt", inst.lastBootedAt)
          put("isRunning", inst.isRunning)
          put("ramLimitMb", inst.ramLimitMb)
          put("storageLimitMb", inst.storageLimitMb)
          put("networkIsolated", inst.networkIsolated)
        },
      )
    }
    registryFile.writeText(arr.toString(2), Charsets.UTF_8)
  }
}
