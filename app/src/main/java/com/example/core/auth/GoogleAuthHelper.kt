package com.example.core.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

sealed interface AuthResult {
  data class Success(val user: FirebaseUser) : AuthResult
  data object Cancelled : AuthResult
  data object NoCredential : AuthResult
  data class Error(val message: String) : AuthResult
}

object GoogleAuthHelper {

  private const val TAG = "GoogleAuthHelper"

  private fun resolveWebClientId(context: Context): String {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    return if (resId != 0) runCatching { context.getString(resId) }.getOrDefault("") else ""
  }

  /**
   * Silent auto sign-in for returning users using GetGoogleIdOption (one option per request).
   */
  suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
    if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) return null
    val existing = runCatching { Firebase.auth.currentUser }.getOrNull()
    if (existing != null) return existing
    val activity = context.findActivity() ?: return null
    val serverClientId = resolveWebClientId(context)
    if (serverClientId.isBlank()) return null

    return try {
      val credentialManager = CredentialManager.create(activity)
      val googleIdOption = GetGoogleIdOption.Builder()
        .setServerClientId(serverClientId)
        .setFilterByAuthorizedAccounts(true)
        .setAutoSelectEnabled(true)
        .build()

      val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

      val response = credentialManager.getCredential(activity, request)
      signInWithCredential(response.credential)
    } catch (e: CancellationException) {
      throw e
    } catch (e: NoCredentialException) {
      Log.d(TAG, "No previously authorized Google account for silent sign-in")
      null
    } catch (e: GetCredentialCancellationException) {
      Log.w(TAG, "Silent Google sign-in cancelled by user")
      null
    } catch (e: Exception) {
      Log.w(TAG, "Silent Google sign-in skipped: ${e.message}")
      null
    }
  }

  /**
   * Interactive Google Sign-In button handler using GetSignInWithGoogleOption (one option per request).
   */
  suspend fun signInWithGoogle(context: Context): AuthResult {
    if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
      return AuthResult.Error("Google Sign-In is unavailable in this build (missing google-services.json). Tap Skip to use all local features.")
    }
    val activity = context.findActivity()
      ?: return AuthResult.Error("Unable to access current window for Google Sign-In.")
    val serverClientId = resolveWebClientId(context)
    if (serverClientId.isBlank()) {
      return AuthResult.Error("Google Sign-In is not configured for this build.")
    }

    return try {
      val credentialManager = CredentialManager.create(activity)
      val signInOption = GetSignInWithGoogleOption.Builder(serverClientId)
        .build()
      val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

      val response = credentialManager.getCredential(activity, request)
      val user = signInWithCredential(response.credential)
      if (user != null) {
        AuthResult.Success(user)
      } else {
        AuthResult.Error("Google returned an unexpected credential type.")
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: GetCredentialCancellationException) {
      Log.w(TAG, "User cancelled Google Sign-In dialog")
      AuthResult.Cancelled
    } catch (e: NoCredentialException) {
      Log.w(TAG, "No Google account available on device: ${e.message}")
      AuthResult.NoCredential
    } catch (e: GetCredentialException) {
      Log.e(TAG, "CredentialManager error: ${e.type} - ${e.message}", e)
      AuthResult.Error(e.message ?: "Google Sign-In failed. Check your Google account and try again.")
    } catch (e: Exception) {
      Log.e(TAG, "Firebase Google sign-in failed: ${e.message}", e)
      AuthResult.Error(e.message ?: "Could not sign in with Google right now.")
    }
  }

  private suspend fun signInWithCredential(credential: androidx.credentials.Credential): FirebaseUser? {
    if (credential is CustomCredential &&
      credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
      val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
      val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
      val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
      return authResult.user
    }
    return null
  }

  /**
   * Signs out of Firebase Auth and clears Credential Manager state safely under NonCancellable.
   */
  suspend fun signOut(context: Context) {
    withContext(NonCancellable) {
      runCatching {
        val credentialManager = CredentialManager.create(context)
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      }.onFailure {
        Log.w(TAG, "clearCredentialState warning: ${it.message}")
      }
      runCatching {
        Firebase.auth.signOut()
      }.onFailure {
        Log.w(TAG, "Firebase signOut warning: ${it.message}")
      }
    }
  }
}
