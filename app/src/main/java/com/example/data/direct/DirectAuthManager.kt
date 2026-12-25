package com.example.data.direct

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
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface DirectAuthState {
    data object Loading : DirectAuthState
    data object SignedOut : DirectAuthState
    data class SignedIn(
        val uid: String,
        val displayName: String,
        val photoUrl: String?
    ) : DirectAuthState
    data class Error(val message: String) : DirectAuthState
}

fun Context?.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

class DirectAuthManager(private val appContext: Context) {
    private companion object {
        const val TAG = "DirectAuth"
    }

    private val credentialManager: CredentialManager? by lazy {
        runCatching { CredentialManager.create(appContext) }
            .onFailure { Log.w(TAG, "CredentialManager unavailable: ${it.message}") }
            .getOrNull()
    }

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _authState.value = currentUserToState(firebaseAuth.currentUser)
    }

    private var listenerAttached = false

    private val _authState = MutableStateFlow<DirectAuthState>(
        currentUserToState(DirectFirebaseBootstrap.getAuthOrNull(appContext)?.currentUser)
    )
    val authState: StateFlow<DirectAuthState> = _authState.asStateFlow()

    val currentUser: FirebaseUser?
        get() = DirectFirebaseBootstrap.getAuthOrNull(appContext)?.currentUser

    init {
        attachAuthListenerIfNeeded()
    }

    private fun attachAuthListenerIfNeeded() {
        if (listenerAttached) return
        val auth = DirectFirebaseBootstrap.getAuthOrNull(appContext) ?: return
        auth.addAuthStateListener(authListener)
        listenerAttached = true
    }

    fun release() {
        if (!listenerAttached) return
        DirectFirebaseBootstrap.getAuthOrNull(appContext)?.removeAuthStateListener(authListener)
        listenerAttached = false
    }

    private fun currentUserToState(user: FirebaseUser?): DirectAuthState {
        return if (user != null) {
            DirectAuthState.SignedIn(
                uid = user.uid,
                displayName = user.displayName ?: "MetaTools User",
                photoUrl = user.photoUrl?.toString()
            )
        } else {
            DirectAuthState.SignedOut
        }
    }

    fun refreshState() {
        attachAuthListenerIfNeeded()
        _authState.value = currentUserToState(DirectFirebaseBootstrap.getAuthOrNull(appContext)?.currentUser)
    }

    /**
     * Silent auto sign-in when Direct is opened by a returning user.
     * Uses GetGoogleIdOption in its own GetCredentialRequest.
     */
    suspend fun attemptAutoSignIn(activityContext: Context): Boolean {
        val auth = DirectFirebaseBootstrap.getAuthOrNull(appContext) ?: run {
            _authState.value = DirectAuthState.SignedOut
            return false
        }
        attachAuthListenerIfNeeded()
        auth.currentUser?.let {
            _authState.value = currentUserToState(it)
            return true
        }
        val cm = credentialManager ?: return false
        val activity = activityContext.findActivity() ?: return false
        val serverClientId = DirectFirebaseBootstrap.getWebClientId(appContext)
        if (serverClientId.isEmpty()) {
            Log.w(TAG, "Auto sign-in skipped: default_web_client_id missing.")
            _authState.value = DirectAuthState.SignedOut
            return false
        }
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .setServerClientId(serverClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = cm.getCredential(request = request, context = activity)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                _authState.value = currentUserToState(authResult.user)
                authResult.user != null
            } else {
                _authState.value = DirectAuthState.SignedOut
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No authorized Google credential for silent sign-in: ${e.message}")
            _authState.value = DirectAuthState.SignedOut
            false
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Silent Google sign-in canceled: ${e.message}")
            _authState.value = DirectAuthState.SignedOut
            false
        } catch (e: Exception) {
            Log.w(TAG, "Silent Google sign-in failed: ${e.message}")
            _authState.value = DirectAuthState.SignedOut
            false
        }
    }

    /**
     * Interactive Google Sign-In using GetSignInWithGoogleOption (one option per request).
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        val auth = DirectFirebaseBootstrap.getAuthOrNull(appContext) ?: run {
            val msg = "Firebase Authentication could not initialize. Rebuild with google-services.json included."
            Log.e(TAG, msg)
            _authState.value = DirectAuthState.Error(msg)
            return Result.failure(IllegalStateException(msg))
        }
        attachAuthListenerIfNeeded()
        val cm = credentialManager ?: run {
            val msg = "Google Sign-In is unavailable on this device."
            _authState.value = DirectAuthState.Error(msg)
            return Result.failure(IllegalStateException(msg))
        }
        val activity = activityContext.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to open sign-in screen from this context."))
        val serverClientId = DirectFirebaseBootstrap.getWebClientId(appContext)
        if (serverClientId.isEmpty()) {
            val msg = "Google OAuth Web Client ID (default_web_client_id) is missing. Check google-services.json and rebuild."
            Log.e(TAG, msg)
            _authState.value = DirectAuthState.Error(msg)
            return Result.failure(IllegalStateException(msg))
        }

        _authState.value = DirectAuthState.Loading
        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val result = cm.getCredential(request = request, context = activity)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Sign-in succeeded without user profile."))
                _authState.value = currentUserToState(user)
                Result.success(user)
            } else {
                val msg = "Unexpected credential type returned by Google Sign-In."
                _authState.value = DirectAuthState.Error(msg)
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: CancellationException) {
            _authState.value = currentUserToState(auth.currentUser)
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Interactive Google Sign-In canceled (check SHA-1/SHA-256 registration if unexpected): ${e.message}")
            _authState.value = currentUserToState(auth.currentUser)
            Result.failure(IllegalStateException("Sign-in was canceled. Please select a Google account to continue."))
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials on device: ${e.message}")
            val msg = "No Google account found on this device. Add a Google account in device settings and retry."
            _authState.value = DirectAuthState.Error(msg)
            Result.failure(e)
        } catch (e: GoogleIdTokenParsingException) {
            Log.w(TAG, "Invalid Google ID token: ${e.message}")
            val msg = "Could not verify Google account token. Please try again."
            _authState.value = DirectAuthState.Error(msg)
            Result.failure(e)
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Credential Manager error (${e.type}): ${e.errorMessage}")
            val msg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: "Google Sign-In failed. Please try again."
            _authState.value = DirectAuthState.Error(msg)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected Google Sign-In failure: ${e.message}", e)
            val msg = e.message?.takeIf { it.isNotBlank() } ?: "Sign-in failed. Please retry."
            _authState.value = DirectAuthState.Error(msg)
            Result.failure(e)
        }
    }

    suspend fun signOut(): Result<Unit> = withContext(NonCancellable) {
        try {
            DirectFirebaseBootstrap.getAuthOrNull(appContext)?.signOut()
            runCatching {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            }
            _authState.value = DirectAuthState.SignedOut
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
