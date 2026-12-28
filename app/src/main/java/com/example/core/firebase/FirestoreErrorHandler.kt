package com.example.core.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
  CREATE,
  UPDATE,
  DELETE,
  LIST,
  GET,
  WRITE,
}

fun handleFirestoreError(
  error: Exception,
  operationType: OperationType,
  path: String?,
): FirebaseFirestoreException? {
  val fsException = generateSequence<Throwable>(error) { it.cause }
    .filterIsInstance<FirebaseFirestoreException>()
    .firstOrNull()

  val user = runCatching { Firebase.auth.currentUser }.getOrNull()
  val payload = JSONObject().apply {
    put("error", error.message ?: error.javaClass.simpleName)
    put("operationType", operationType.name)
    put("path", path ?: "")
    put("firestoreCode", fsException?.code?.name ?: "UNKNOWN")
    put(
      "authInfo",
      JSONObject().apply {
        put("userId", user?.uid ?: "")
        put("email", user?.email ?: "")
        put("emailVerified", user?.isEmailVerified ?: false)
        put("isAnonymous", user?.isAnonymous ?: false)
        put("tenantId", user?.tenantId ?: "")
        put(
          "providerInfo",
          JSONArray().apply {
            user?.providerData?.forEach { info ->
              put(
                JSONObject().apply {
                  put("providerId", info.providerId)
                  put("email", info.email ?: "")
                  put("displayName", info.displayName ?: "")
                }
              )
            }
          }
        )
      }
    )
  }

  Log.e("FirestoreError", payload.toString())
  return fsException
}
