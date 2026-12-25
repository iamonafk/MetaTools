package com.example.data.direct

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Centralized, crash-safe Firebase bootstrap for MetaTools Direct.
 * Uses only the real configuration generated from app/google-services.json
 * and res/values/firebase_applet_config.xml — never uses dummy credentials.
 */
object DirectFirebaseBootstrap {
    private const val TAG = "DirectFirebase"

    fun ensureInitialized(context: Context): FirebaseApp? {
        val appContext = context.applicationContext
        val existing = runCatching { FirebaseApp.getApps(appContext).firstOrNull() }.getOrNull()
        if (existing != null) return existing

        val options = runCatching { FirebaseOptions.fromResource(appContext) }
            .onFailure { Log.w(TAG, "Unable to read FirebaseOptions from resources: ${it.message}") }
            .getOrNull()
            ?: run {
                Log.w(TAG, "Firebase resources missing (app/google-services.json not bundled in this APK).")
                return null
            }

        return runCatching {
            FirebaseApp.initializeApp(appContext, options)
        }.onFailure {
            Log.e(TAG, "FirebaseApp.initializeApp failed: ${it.message}", it)
        }.getOrNull()
    }

    fun getAuthOrNull(context: Context): FirebaseAuth? {
        val app = ensureInitialized(context) ?: return null
        return runCatching {
            Firebase.auth(app)
        }.onFailure {
            Log.e(TAG, "Firebase.auth failed: ${it.message}", it)
        }.getOrNull()
    }

    @SuppressLint("DiscouragedApi")
    fun getDatabaseId(context: Context): String {
        val appContext = context.applicationContext
        return runCatching {
            val resId = appContext.resources.getIdentifier(
                "firestore_database_id",
                "string",
                appContext.packageName
            )
            if (resId == 0) "" else appContext.getString(resId).trim()
        }.getOrDefault("")
    }

    fun getFirestore(context: Context): FirebaseFirestore {
        val app = ensureInitialized(context)
            ?: error("Firebase Firestore could not initialize because google-services.json is missing from this APK.")
        val dbId = getDatabaseId(context)
        require(dbId.isNotEmpty()) {
            "Firestore database ID resource (firestore_database_id) is missing."
        }
        return FirebaseFirestore.getInstance(app, dbId)
    }

    @SuppressLint("DiscouragedApi")
    fun getWebClientId(context: Context): String {
        val appContext = context.applicationContext
        return runCatching {
            val resId = appContext.resources.getIdentifier(
                "default_web_client_id",
                "string",
                appContext.packageName
            )
            if (resId == 0) "" else appContext.getString(resId).trim()
        }.getOrDefault("")
    }

    fun isFullyConfigured(context: Context): Boolean =
        ensureInitialized(context) != null &&
            getWebClientId(context).isNotEmpty() &&
            getDatabaseId(context).isNotEmpty()
}
