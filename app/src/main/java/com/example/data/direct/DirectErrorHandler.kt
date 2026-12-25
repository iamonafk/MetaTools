package com.example.data.direct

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
    WRITE
}

object DirectErrorHandler {
    private const val TAG = "FirestoreError"

    fun handleFirestoreError(
        exception: Throwable,
        operationType: OperationType,
        path: String
    ): String {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val fsCode = generateSequence(exception) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
            ?.code
            ?.name ?: "UNKNOWN"

        val providerArray = JSONArray().apply {
            currentUser?.providerData?.forEach { info ->
                put(
                    JSONObject().apply {
                        put("providerId", info.providerId)
                        put("email", info.email ?: "")
                        put("displayName", info.displayName ?: "")
                    }
                )
            }
        }

        val payload = JSONObject().apply {
            put("error", exception.message ?: exception.javaClass.simpleName)
            put("code", fsCode)
            put("operationType", operationType.name.lowercase())
            put("path", path)
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser?.uid ?: "signed_out")
                    put("emailVerified", currentUser?.isEmailVerified ?: false)
                    put("providerInfo", providerArray)
                }
            )
        }
        Log.e(TAG, payload.toString())

        return when (fsCode) {
            "PERMISSION_DENIED" -> "Access denied for this action. Check your sign-in and privacy permissions."
            "UNAVAILABLE" -> "Network unavailable. Your message will stay queued until you reconnect."
            "RESOURCE_EXHAUSTED" -> "Limit reached. Try again shortly."
            "DEADLINE_EXCEEDED" -> "Request timed out. Please retry."
            "INVALID_ARGUMENT" -> "Invalid data format for this action."
            else -> exception.message?.takeIf { it.isNotBlank() } ?: "Unable to complete request."
        }
    }
}
