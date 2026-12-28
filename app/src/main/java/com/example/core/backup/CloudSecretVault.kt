package com.example.core.backup

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts user-entered Cloud Sync tokens (GitHub PAT, WebDAV password, Supabase key)
 * at rest in DataStore using an Android Keystore AES-256-GCM key when available.
 */
object CloudSecretVault {
  private const val ANDROID_KEYSTORE = "AndroidKeyStore"
  private const val KEY_ALIAS = "deviceguard_cloud_secret_key_v1"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val ENC_PREFIX = "enc_v1:"
  private const val FALLBACK_PREFIX = "b64_v1:"
  private const val GCM_IV_LEN = 12
  private const val GCM_TAG_BITS = 128

  fun encrypt(plainText: String): String {
    val trimmed = plainText.trim()
    if (trimmed.isEmpty()) return ""
    val encrypted = runCatching {
      val key = getOrCreateKey()
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, key)
      val iv = cipher.iv
      val cipherBytes = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
      val combined = ByteArray(iv.size + cipherBytes.size)
      System.arraycopy(iv, 0, combined, 0, iv.size)
      System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
      ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrNull()

    return encrypted ?: (FALLBACK_PREFIX + Base64.encodeToString(trimmed.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
  }

  fun decrypt(stored: String): String {
    if (stored.isBlank()) return ""
    if (stored.startsWith(ENC_PREFIX)) {
      return runCatching {
        val combined = Base64.decode(stored.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
        if (combined.size <= GCM_IV_LEN) return ""
        val iv = combined.copyOfRange(0, GCM_IV_LEN)
        val cipherBytes = combined.copyOfRange(GCM_IV_LEN, combined.size)
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
      }.getOrDefault("")
    }
    if (stored.startsWith(FALLBACK_PREFIX)) {
      return runCatching {
        String(Base64.decode(stored.removePrefix(FALLBACK_PREFIX), Base64.NO_WRAP), Charsets.UTF_8)
      }.getOrDefault("")
    }
    return stored
  }

  private fun getOrCreateKey(): SecretKey {
    val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
    if (existing != null) return existing.secretKey

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    generator.init(spec)
    return generator.generateKey()
  }
}
