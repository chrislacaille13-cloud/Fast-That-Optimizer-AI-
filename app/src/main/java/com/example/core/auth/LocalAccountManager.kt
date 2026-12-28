package com.example.core.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.localAccountDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "fto_local_accounts",
)

data class LocalAccount(
  val identifier: String,
  val displayName: String,
  val createdAtMillis: Long,
)

sealed interface LocalAuthResult {
  data class Success(val account: LocalAccount) : LocalAuthResult
  data class Error(val message: String) : LocalAuthResult
}

/**
 * Fully offline, on-device account manager (salted iterated SHA-256 hashes stored in DataStore).
 * Works identically in GitHub Actions APKs, offline devices, and Google-configured builds.
 */
class LocalAccountManager(private val context: Context) {

  private object Keys {
    val ACCOUNTS_JSON = stringPreferencesKey("accounts_json")
    val ACTIVE_IDENTIFIER = stringPreferencesKey("active_identifier")
  }

  companion object {
    private const val HASH_ITERATIONS = 10_000
    private const val SALT_BYTES = 16
  }

  val activeAccount: Flow<LocalAccount?> = context.localAccountDataStore.data
    .catch { e ->
      if (e is IOException) emit(emptyPreferences()) else throw e
    }
    .map { prefs ->
      val activeId = prefs[Keys.ACTIVE_IDENTIFIER]?.trim()?.lowercase().orEmpty()
      if (activeId.isBlank()) return@map null
      val mapJson = runCatching { JSONObject(prefs[Keys.ACCOUNTS_JSON] ?: "{}") }.getOrNull() ?: return@map null
      val entry = mapJson.optJSONObject(activeId) ?: return@map null
      LocalAccount(
        identifier = activeId,
        displayName = entry.optString("displayName", activeId),
        createdAtMillis = entry.optLong("createdAtMillis", 0L),
      )
    }

  suspend fun hasAnyAccount(): Boolean = withContext(Dispatchers.IO) {
    val prefs = context.localAccountDataStore.data.first()
    val mapJson = runCatching { JSONObject(prefs[Keys.ACCOUNTS_JSON] ?: "{}") }.getOrNull()
    (mapJson?.length() ?: 0) > 0
  }

  suspend fun register(
    displayName: String,
    rawIdentifier: String,
    password: String,
  ): LocalAuthResult = withContext(Dispatchers.IO) {
    val cleanName = displayName.trim()
    val identifier = rawIdentifier.trim().lowercase()

    if (cleanName.length < 2) return@withContext LocalAuthResult.Error("Enter a display name (at least 2 characters).")
    if (identifier.length < 3 || identifier.contains(" ")) {
      return@withContext LocalAuthResult.Error("Enter a username or email (no spaces, at least 3 characters).")
    }
    if (password.length < 4) return@withContext LocalAuthResult.Error("Password must be at least 4 characters.")

    val prefs = context.localAccountDataStore.data.first()
    val accountsJson = runCatching { JSONObject(prefs[Keys.ACCOUNTS_JSON] ?: "{}") }.getOrDefault(JSONObject())
    if (accountsJson.has(identifier)) {
      return@withContext LocalAuthResult.Error("An account with \"$identifier\" already exists. Switch to Sign In.")
    }

    val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
    val hash = deriveHash(password, salt)
    val now = System.currentTimeMillis()

    accountsJson.put(
      identifier,
      JSONObject().apply {
        put("displayName", cleanName.take(60))
        put("saltHex", salt.toHex())
        put("hashHex", hash.toHex())
        put("createdAtMillis", now)
      }
    )

    context.localAccountDataStore.edit {
      it[Keys.ACCOUNTS_JSON] = accountsJson.toString()
      it[Keys.ACTIVE_IDENTIFIER] = identifier
    }

    LocalAuthResult.Success(
      LocalAccount(
        identifier = identifier,
        displayName = cleanName.take(60),
        createdAtMillis = now,
      )
    )
  }

  suspend fun signIn(
    rawIdentifier: String,
    password: String,
  ): LocalAuthResult = withContext(Dispatchers.IO) {
    val identifier = rawIdentifier.trim().lowercase()
    if (identifier.isBlank() || password.isBlank()) {
      return@withContext LocalAuthResult.Error("Enter both your username/email and password.")
    }

    val prefs = context.localAccountDataStore.data.first()
    val accountsJson = runCatching { JSONObject(prefs[Keys.ACCOUNTS_JSON] ?: "{}") }.getOrDefault(JSONObject())
    val entry = accountsJson.optJSONObject(identifier)
      ?: return@withContext LocalAuthResult.Error("Account not found on this device. Tap Create Account to register.")

    val salt = entry.optString("saltHex").hexToBytes()
    val expectedHash = entry.optString("hashHex").hexToBytes()
    if (salt.isEmpty() || expectedHash.isEmpty()) {
      return@withContext LocalAuthResult.Error("Saved account data is corrupted. Create a new account.")
    }

    val actualHash = deriveHash(password, salt)
    if (!MessageDigest.isEqual(actualHash, expectedHash)) {
      return@withContext LocalAuthResult.Error("Incorrect password. Please try again.")
    }

    context.localAccountDataStore.edit {
      it[Keys.ACTIVE_IDENTIFIER] = identifier
    }

    LocalAuthResult.Success(
      LocalAccount(
        identifier = identifier,
        displayName = entry.optString("displayName", identifier),
        createdAtMillis = entry.optLong("createdAtMillis", 0L),
      )
    )
  }

  suspend fun signOut() {
    context.localAccountDataStore.edit {
      it.remove(Keys.ACTIVE_IDENTIFIER)
    }
  }

  private fun deriveHash(password: String, salt: ByteArray): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    val pwdBytes = password.toByteArray(Charsets.UTF_8)
    var current = ByteArray(salt.size + pwdBytes.size)
    System.arraycopy(salt, 0, current, 0, salt.size)
    System.arraycopy(pwdBytes, 0, current, salt.size, pwdBytes.size)
    repeat(HASH_ITERATIONS) {
      digest.reset()
      current = digest.digest(current)
    }
    return current
  }

  private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

  private fun String.hexToBytes(): ByteArray {
    if (length % 2 != 0 || isEmpty()) return ByteArray(0)
    return runCatching {
      ByteArray(length / 2) { i ->
        substring(i * 2, i * 2 + 2).toInt(16).toByte()
      }
    }.getOrDefault(ByteArray(0))
  }
}
