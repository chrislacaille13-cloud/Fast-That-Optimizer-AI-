package com.example.core.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AppSourceCategory(val label: String) {
  INSTALLED("Installed"),
  PLAY_STORE("Play Store"),
  BUILT_IN("Built-in"),
}

data class ManagedAppInfo(
  val packageName: String,
  val label: String,
  val versionName: String,
  val versionCode: Long,
  val targetSdk: Int,
  val apkSizeBytes: Long,
  val sourceCategory: AppSourceCategory,
  val installerPackage: String?,
  val isSystemApp: Boolean,
  val isUpdatedSystemApp: Boolean,
  val isDebuggable: Boolean,
  val icon: Drawable?,
  val firstInstallTime: Long,
  val lastUpdateTime: Long,
)

data class MicroGComponentStatus(
  val packageName: String,
  val displayName: String,
  val role: String,
  val isInstalled: Boolean,
  val versionName: String?,
  val versionCode: Long?,
  val installerPackage: String?,
  val isLaunchable: Boolean,
)

data class MicroGOverview(
  val components: List<MicroGComponentStatus>,
  val hasMicroGRe: Boolean,
  val hasLegacyMicroG: Boolean,
  val hasPlayServices: Boolean,
  val hasFakeOrPlayStore: Boolean,
  val hasSignatureSpoofPermissionDeclared: Boolean,
)

class AppManagerInspector(private val context: Context) {

  companion object {
    const val PKG_PLAY_STORE = "com.android.vending"
    const val PKG_MICROG_RE = "app.revanced.android.gms"
    const val PKG_MICROG_LEGACY = "com.mgoogle.android.gms"
    const val PKG_GMS_CORE = "com.google.android.gms"
    const val PKG_GSF = "com.google.android.gsf"
    const val PKG_DROIDGUARD = "org.microg.gms.droidguard"
    const val PKG_UNIFIED_NLP = "org.microg.nlp"
    const val PKG_REVANCED_MANAGER = "app.revanced.manager.flutter"

    private val MICROG_CATALOG = listOf(
      Triple(PKG_MICROG_RE, "microG-RE (GmsCore)", "Modern ReVanced / microG-RE services fork"),
      Triple(PKG_MICROG_LEGACY, "Vanced microG (Legacy)", "Legacy microG package for older patched apps"),
      Triple(PKG_GMS_CORE, "GmsCore / Play Services", "Core Google Mobile Services or microG GmsCore"),
      Triple(PKG_PLAY_STORE, "Play Store / Companion", "Google Play Store or microG FakeStore"),
      Triple(PKG_GSF, "Services Framework (GSF)", "Google Services Framework identifier service"),
      Triple(PKG_DROIDGUARD, "microG DroidGuard", "SafetyNet / Play Integrity compatibility helper"),
      Triple(PKG_UNIFIED_NLP, "UnifiedNlp", "Open-source location backend for microG"),
      Triple(PKG_REVANCED_MANAGER, "ReVanced Manager", "App patcher companion for microG-RE setups"),
    )
  }

  suspend fun loadLaunchableApps(): List<ManagedAppInfo> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_LAUNCHER)
    }
    val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
    } else {
      @Suppress("DEPRECATION")
      pm.queryIntentActivities(launcherIntent, 0)
    }

    val seenPackages = HashSet<String>()
    val result = mutableListOf<ManagedAppInfo>()
    for (ri in resolved) {
      val pkg = ri.activityInfo?.packageName ?: continue
      if (!seenPackages.add(pkg)) continue
      val appInfo = buildManagedAppInfo(pm, pkg) ?: continue
      result.add(appInfo)
    }
    result.sortedBy { it.label.lowercase() }
  }

  suspend fun inspectMicroG(): MicroGOverview = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val components = MICROG_CATALOG.map { (pkg, name, role) ->
      val pi = getPackageInfoSafely(pm, pkg)
      val installed = pi != null
      val versionCode = pi?.let {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) it.longVersionCode
        else @Suppress("DEPRECATION") it.versionCode.toLong()
      }
      val installer = if (installed) getInstallerPackageSafely(pm, pkg) else null
      val launchable = installed && pm.getLaunchIntentForPackage(pkg) != null
      MicroGComponentStatus(
        packageName = pkg,
        displayName = name,
        role = role,
        isInstalled = installed,
        versionName = pi?.versionName,
        versionCode = versionCode,
        installerPackage = installer,
        isLaunchable = launchable,
      )
    }

    val fakeSigDeclared = runCatching {
      val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPermissionInfo("android.permission.FAKE_PACKAGE_SIGNATURE", PackageManager.GET_META_DATA)
      } else {
        @Suppress("DEPRECATION")
        pm.getPermissionInfo("android.permission.FAKE_PACKAGE_SIGNATURE", PackageManager.GET_META_DATA)
      }
      pi != null
    }.getOrDefault(false)

    MicroGOverview(
      components = components,
      hasMicroGRe = components.any { it.packageName == PKG_MICROG_RE && it.isInstalled },
      hasLegacyMicroG = components.any { it.packageName == PKG_MICROG_LEGACY && it.isInstalled },
      hasPlayServices = components.any { it.packageName == PKG_GMS_CORE && it.isInstalled },
      hasFakeOrPlayStore = components.any { it.packageName == PKG_PLAY_STORE && it.isInstalled },
      hasSignatureSpoofPermissionDeclared = fakeSigDeclared,
    )
  }

  fun launchApp(packageName: String): Boolean {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    return runCatching {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  private fun buildManagedAppInfo(pm: PackageManager, pkg: String): ManagedAppInfo? {
    val pi = getPackageInfoSafely(pm, pkg) ?: return null
    val ai = pi.applicationInfo ?: return null
    val label = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(pkg)
    val icon = runCatching { pm.getApplicationIcon(ai) }.getOrNull()
    val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    val isUpdatedSystem = (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
    val isDebuggable = (ai.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    val installer = getInstallerPackageSafely(pm, pkg)
    val apkSize = runCatching { File(ai.sourceDir).length() }.getOrDefault(0L)
    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      pi.longVersionCode
    } else {
      @Suppress("DEPRECATION")
      pi.versionCode.toLong()
    }

    val category = when {
      isSystem -> AppSourceCategory.BUILT_IN
      installer == PKG_PLAY_STORE -> AppSourceCategory.PLAY_STORE
      else -> AppSourceCategory.INSTALLED
    }

    return ManagedAppInfo(
      packageName = pkg,
      label = label,
      versionName = pi.versionName ?: "?",
      versionCode = versionCode,
      targetSdk = ai.targetSdkVersion,
      apkSizeBytes = apkSize,
      sourceCategory = category,
      installerPackage = installer,
      isSystemApp = isSystem,
      isUpdatedSystemApp = isUpdatedSystem,
      isDebuggable = isDebuggable,
      icon = icon,
      firstInstallTime = pi.firstInstallTime,
      lastUpdateTime = pi.lastUpdateTime,
    )
  }

  private fun getPackageInfoSafely(pm: PackageManager, pkg: String): PackageInfo? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
    } else {
      @Suppress("DEPRECATION")
      pm.getPackageInfo(pkg, 0)
    }
  }.getOrNull()

  private fun getInstallerPackageSafely(pm: PackageManager, pkg: String): String? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      pm.getInstallSourceInfo(pkg).installingPackageName
    } else {
      @Suppress("DEPRECATION")
      pm.getInstallerPackageName(pkg)
    }
  }.getOrNull()
}
