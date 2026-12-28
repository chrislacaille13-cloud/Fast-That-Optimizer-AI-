package com.example.core.scanner

import android.app.admin.DevicePolicyManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.core.model.IntegrityScanResult
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

class RemediationExecutor(private val context: Context) {

  fun openDeveloperOptions(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openSecuritySettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_SECURITY_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openSetScreenLock(): Boolean = launchFirstAvailable(
    Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD),
    Intent(Settings.ACTION_SECURITY_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openSystemUpdate(): Boolean = launchFirstAvailable(
    Intent("android.settings.SYSTEM_UPDATE_SETTINGS"),
    Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openFactoryResetSettings(): Boolean = launchFirstAvailable(
    Intent("android.settings.BACKUP_AND_RESET_SETTINGS"),
    Intent(Settings.ACTION_PRIVACY_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openPlayProtect(): Boolean = launchFirstAvailable(
    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.android.vending")),
    Intent(Settings.ACTION_SECURITY_SETTINGS),
  )

  fun openStorageSettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
    Intent(Settings.ACTION_MEMORY_CARD_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openBatterySettings(): Boolean = launchFirstAvailable(
    Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
    Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openAppManager(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
    Intent(Settings.ACTION_APPLICATION_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openVpnSettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_VPN_SETTINGS),
    Intent(Settings.ACTION_WIRELESS_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openWirelessSettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_WIRELESS_SETTINGS),
    Intent(Settings.ACTION_WIFI_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openDisplaySettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_DISPLAY_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openPrivacySettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_PRIVACY_SETTINGS),
    Intent(Settings.ACTION_SECURITY_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openAccessibilitySettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openDateTimeSettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_DATE_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openNotificationSettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
      putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    },
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openDndSettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS),
    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
    Intent(Settings.ACTION_SOUND_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun openBatterySaverSettings(): Boolean = launchFirstAvailable(
    Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
    Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
    Intent(Settings.ACTION_SETTINGS),
  )

  fun uninstallPackage(packageName: String): Boolean {
    val deleteIntent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
    val detailsIntent = Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.parse("package:$packageName"),
    )
    return launchFirstAvailable(deleteIntent, detailsIntent)
  }

  fun openAppDetails(packageName: String): Boolean = launchFirstAvailable(
    Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.parse("package:$packageName"),
    ),
    Intent(Settings.ACTION_APPLICATION_SETTINGS),
  )

  fun openPlayStoreListing(packageName: String): Boolean = launchFirstAvailable(
    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")),
    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")),
  )

  fun openExternalUrl(url: String): Boolean = launchFirstAvailable(
    Intent(Intent.ACTION_VIEW, Uri.parse(url)),
  )

  fun clearDiagnosticCache(): Long {
    var freedBytes = 0L
    fun deleteRecursive(file: File) {
      if (file.isDirectory) {
        file.listFiles()?.forEach { deleteRecursive(it) }
      }
      if (file != context.cacheDir) {
        val len = if (file.isFile) file.length() else 0L
        if (runCatching { file.delete() }.getOrDefault(false)) {
          freedBytes += len
        }
      }
    }
    runCatching { deleteRecursive(context.cacheDir) }
    return freedBytes
  }

  fun copyToClipboard(label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
  }

  fun shareReport(scan: IntegrityScanResult, asJson: Boolean = false, includeSpecs: Boolean = true) {
    val payload = if (asJson) formatJsonReport(scan, includeSpecs) else formatTextReport(scan, includeSpecs)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "DeviceGuard - APK Builder Integrity Report — Score ${scan.score}/100")
      putExtra(Intent.EXTRA_TEXT, payload)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chooser = Intent.createChooser(intent, "Share Integrity Report").apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
  }

  fun sharePlainText(subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, subject)
      putExtra(Intent.EXTRA_TEXT, text)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chooser = Intent.createChooser(intent, subject).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
  }

  fun shareFile(file: File, mimeType: String, subject: String) {
    val uri = runCatching {
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull() ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_SUBJECT, subject)
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chooser = Intent.createChooser(intent, subject).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
  }

  fun formatTextReport(scan: IntegrityScanResult, includeSpecs: Boolean = true): String {
    val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
    return buildString {
      appendLine("DeviceGuard - APK Builder — Device Integrity & Root Audit")
      appendLine("Date: ${df.format(Date(scan.timestampMillis))}")
      appendLine("Score: ${scan.score}/100 (${scan.verdict.name})")
      appendLine("Summary: ${scan.passCount} pass • ${scan.warnCount} warn • ${scan.failCount} fail • ${scan.infoCount} info")
      if (includeSpecs) {
        appendLine()
        appendLine("Device: ${scan.profile.manufacturer} ${scan.profile.model} (${scan.profile.device})")
        appendLine("Android: ${scan.profile.androidVersion} (API ${scan.profile.sdkInt})")
        appendLine("Security Patch: ${scan.profile.securityPatch}")
        appendLine("Build: ${scan.profile.buildType} / ${scan.profile.buildTags}")
        appendLine("Verified Boot: ${scan.profile.verifiedBootState}")
        appendLine("Keystore: ${scan.profile.keystoreLevel}")
      }
      appendLine()
      appendLine("Checks:")
      for (c in scan.checks) {
        appendLine("[${c.status.label}] ${c.title} — ${c.summary}")
      }
    }
  }

  private fun formatJsonReport(scan: IntegrityScanResult, includeSpecs: Boolean = true): String {
    val checksArray = JSONArray()
    scan.checks.forEach { c ->
      checksArray.put(
        JSONObject().apply {
          put("id", c.id)
          put("title", c.title)
          put("category", c.category.name)
          put("status", c.status.name)
          put("summary", c.summary)
          put("evidence", c.evidence)
          put("remediation", c.remediationHint)
        }
      )
    }
    return JSONObject().apply {
      put("timestamp", scan.timestampMillis)
      put("score", scan.score)
      put("verdict", scan.verdict.name)
      put("rootSignalsFound", scan.rootSignalsFound)
      if (includeSpecs) {
        put("device", "${scan.profile.manufacturer} ${scan.profile.model}")
        put("androidVersion", scan.profile.androidVersion)
        put("securityPatch", scan.profile.securityPatch)
        put("verifiedBootState", scan.profile.verifiedBootState)
        put("keystoreLevel", scan.profile.keystoreLevel)
      }
      put("checks", checksArray)
    }.toString(2)
  }

  private fun launchFirstAvailable(vararg intents: Intent): Boolean {
    for (intent in intents) {
      val resolved = runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
      }.getOrDefault(false)
      if (resolved) return true
    }
    return false
  }
}
