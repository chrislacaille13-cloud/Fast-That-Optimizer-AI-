package com.example.core.scanner

import android.os.Build
import com.example.core.model.OemPlaybook
import com.example.core.model.PlaybookStep

object OemPlaybookProvider {

  val allPlaybooks: List<OemPlaybook> = listOf(
    OemPlaybook(
      id = "pixel",
      displayName = "Google Pixel",
      toolName = "Android Flash Tool / Fastboot",
      summary = "Official signed factory image restoration with clean bootloader relock.",
      wipeWarning = "Relocking the bootloader wipes all user data. Back up photos, messages, and 2FA codes first.",
      steps = listOf(
        PlaybookStep(
          id = "px_backup",
          title = "Back up all personal data",
          description = "Sync Google backup and export local files, photos, and authenticator tokens before modifying partitions.",
        ),
        PlaybookStep(
          id = "px_uninstall_root",
          title = "Remove modules & restore stock image in root manager",
          description = "Open Magisk, KernelSU, or APatch, disable all modules, and choose Complete Uninstall (Restore Images) if available.",
        ),
        PlaybookStep(
          id = "px_download",
          title = "Open official Pixel Factory Images or Android Flash Tool",
          description = "On a computer with Chrome or platform-tools, select your exact Pixel codename and the latest matching build (not older than your current patch).",
          command = "https://flash.android.com",
        ),
        PlaybookStep(
          id = "px_bootloader",
          title = "Reboot into Fastboot Mode",
          description = "Power off, then hold Volume Down + Power, or run adb from a connected PC with USB Debugging enabled.",
          command = "adb reboot bootloader",
        ),
        PlaybookStep(
          id = "px_flash",
          title = "Flash stock factory firmware",
          description = "Run the official flash-all script (Windows: flash-all.bat, macOS/Linux: ./flash-all.sh) so boot, init_boot, vendor, and system match Google signatures.",
          command = "./flash-all.sh",
        ),
        PlaybookStep(
          id = "px_relock",
          title = "Relock the bootloader (only after stock boot succeeds)",
          description = "Confirm the device boots cleanly into stock Android first, return to Fastboot Mode, then execute the lock command.",
          command = "fastboot flashing lock",
          warning = "Never relock while modified boot/system images are flashed — that can trigger a bootloop.",
        ),
        PlaybookStep(
          id = "px_reverify",
          title = "Re-verify with DeviceGuard - APK Builder",
          description = "Complete setup, turn off Developer Options, install DeviceGuard - APK Builder, and run a Deep Scan to confirm Verified Boot is green.",
        ),
      ),
    ),
    OemPlaybook(
      id = "samsung",
      displayName = "Samsung Galaxy",
      toolName = "Odin / Smart Switch",
      summary = "Restore official BL, AP, CP, and CSC firmware packages for Galaxy devices.",
      wipeWarning = "Use CSC (not HOME_CSC) when removing root to ensure a clean factory state; all local data will be erased. Note: Knox warranty bit (0x1) cannot be reset.",
      steps = listOf(
        PlaybookStep(
          id = "sm_backup",
          title = "Back up with Samsung Smart Switch",
          description = "Save contacts, photos, app data, and authentication keys to a PC or Samsung Cloud.",
        ),
        PlaybookStep(
          id = "sm_remove_root",
          title = "Remove root manager & modules",
          description = "Uninstall Magisk/KernelSU modules and remove any patched AP artifacts from internal storage.",
        ),
        PlaybookStep(
          id = "sm_download",
          title = "Download matching official firmware (BL/AP/CP/CSC)",
          description = "Match your exact model number (e.g., SM-S928U) and CSC region code. Do not downgrade the binary/bootloader revision.",
        ),
        PlaybookStep(
          id = "sm_odin_mode",
          title = "Enter Download Mode",
          description = "Power off the Galaxy device. Hold Volume Up + Volume Down together while plugging in the USB cable connected to a Windows PC.",
        ),
        PlaybookStep(
          id = "sm_flash",
          title = "Flash stock firmware in Odin",
          description = "Load BL, AP, CP, and CSC (clean wipe) slots in Odin, ensure Auto Reboot is checked, and click Start. Wait until PASS appears.",
        ),
        PlaybookStep(
          id = "sm_relock",
          title = "Lock bootloader (if unlocked)",
          description = "Enter Download Mode again and long-press Volume Up to choose Device Lock Mode if your model allows bootloader locking.",
          warning = "On Samsung hardware, tripping the Knox e-fuse is permanent even after full stock recovery.",
        ),
        PlaybookStep(
          id = "sm_reverify",
          title = "Re-verify with DeviceGuard - APK Builder",
          description = "Complete setup, disable Developer Options, and run a fresh Deep Scan to confirm no root binaries remain.",
        ),
      ),
    ),
    OemPlaybook(
      id = "oneplus",
      displayName = "OnePlus",
      toolName = "Fastboot / OxygenOS Recovery",
      summary = "Restore official OxygenOS partitions and relock the OnePlus bootloader.",
      wipeWarning = "Flashing stock firmware and relocking erases internal storage. Complete a full backup first.",
      steps = listOf(
        PlaybookStep(
          id = "op_backup",
          title = "Back up data & remove root modules",
          description = "Back up personal files and remove Magisk/KernelSU/APatch modules before starting.",
        ),
        PlaybookStep(
          id = "op_bootloader",
          title = "Boot into Fastboot Mode",
          description = "Use adb or hold Volume Up + Volume Down + Power to enter Fastboot Mode.",
          command = "adb reboot bootloader",
        ),
        PlaybookStep(
          id = "op_flash",
          title = "Flash matching stock boot / init_boot & full ROM",
          description = "Extract your exact OxygenOS version's stock images and flash both A/B slots cleanly, or apply the official full OTA zip twice.",
          command = "fastboot flash boot_a boot.img && fastboot flash boot_b boot.img",
        ),
        PlaybookStep(
          id = "op_relock",
          title = "Relock bootloader after confirming stock boot",
          description = "Boot into stock OxygenOS once to verify integrity, then return to Fastboot and lock.",
          command = "fastboot flashing lock",
          warning = "Only relock when 100% stock firmware is installed on both A/B slots.",
        ),
        PlaybookStep(
          id = "op_reverify",
          title = "Re-verify with DeviceGuard - APK Builder",
          description = "Re-run Deep Scan to verify clean partitions, zero root signals, and green Verified Boot.",
        ),
      ),
    ),
    OemPlaybook(
      id = "xiaomi",
      displayName = "Xiaomi / Redmi / POCO",
      toolName = "Mi Flash Tool",
      summary = "Official Fastboot ROM clean flash with Verified Boot lock.",
      wipeWarning = "Select 'clean all and lock' only with the matching regional Fastboot ROM (Global vs CN) to avoid bricking.",
      steps = listOf(
        PlaybookStep(
          id = "mi_backup",
          title = "Back up Mi Cloud & local files",
          description = "Save photos, chats, and 2FA backups before entering Fastboot.",
        ),
        PlaybookStep(
          id = "mi_region",
          title = "Verify device region before locking",
          description = "Check whether your phone shipped with Global, EEA, India, or CN firmware. Locking with the wrong region ROM will refuse to boot.",
        ),
        PlaybookStep(
          id = "mi_fastboot",
          title = "Enter Fastboot Mode",
          description = "Power off, then hold Volume Down + Power until the Fastboot screen appears.",
          command = "adb reboot bootloader",
        ),
        PlaybookStep(
          id = "mi_flash",
          title = "Flash official Fastboot TGZ in Mi Flash Tool",
          description = "Extract the official ROM archive, load its folder in Mi Flash, choose 'clean all and lock', and click Flash.",
          warning = "Do not disconnect USB during flashing.",
        ),
        PlaybookStep(
          id = "mi_reverify",
          title = "Re-verify with DeviceGuard - APK Builder",
          description = "Finish initial setup and run Deep Scan to confirm clean build keys and locked bootloader.",
        ),
      ),
    ),
    OemPlaybook(
      id = "generic",
      displayName = "Generic Android",
      toolName = "OEM Flash Utility / Fastboot",
      summary = "Universal unroot, stock partition recovery, and hardening workflow.",
      wipeWarning = "Always back up your data first. Flashing incompatible images or relocking with custom ROMs can lock out the device.",
      steps = listOf(
        PlaybookStep(
          id = "gn_backup",
          title = "Back up all data & remove root apps",
          description = "Export important files and uninstall Magisk, KernelSU, APatch, LSPosed, or SuperSU managers.",
        ),
        PlaybookStep(
          id = "gn_modules",
          title = "Disable modules & restore stock boot image",
          description = "Inside your root manager, restore stock boot/init_boot images and uninstall root completely.",
        ),
        PlaybookStep(
          id = "gn_rom",
          title = "Flash official stock firmware from OEM",
          description = "Use your manufacturer's official rescue/flash utility (e.g., Software Fix, Xperia Companion, Fastboot) to reinstall signed system partitions.",
          command = "adb reboot bootloader",
        ),
        PlaybookStep(
          id = "gn_wipe",
          title = "Perform clean factory data reset",
          description = "Use System Settings → Reset options to remove residual /data/adb scripts and untrusted configs.",
        ),
        PlaybookStep(
          id = "gn_harden",
          title = "Disable Developer Options & enable screen lock",
          description = "Turn off USB Debugging, Developer Options, and enable a PIN/biometric lock screen.",
        ),
        PlaybookStep(
          id = "gn_reverify",
          title = "Re-verify with DeviceGuard - APK Builder",
          description = "Run a fresh Deep Scan to confirm all integrity checks pass and compare your trust score in History.",
        ),
      ),
    ),
  )

  fun detectPlaybookId(): String {
    val mfg = Build.MANUFACTURER.lowercase()
    val brand = Build.BRAND.lowercase()
    return when {
      mfg.contains("google") || brand.contains("google") -> "pixel"
      mfg.contains("samsung") || brand.contains("samsung") -> "samsung"
      mfg.contains("oneplus") || brand.contains("oneplus") -> "oneplus"
      mfg.contains("xiaomi") || brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> "xiaomi"
      else -> "generic"
    }
  }

  fun getById(id: String): OemPlaybook =
    allPlaybooks.firstOrNull { it.id == id } ?: allPlaybooks.last()
}
