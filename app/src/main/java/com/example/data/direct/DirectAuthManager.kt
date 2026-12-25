package com.example.data.direct

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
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
    private val auth = Firebase.auth
    private val credentialManager = CredentialManager.create(appContext)

    private val _authState = MutableStateFlow<DirectAuthState>(currentUserToState(auth.currentUser))
    val authState: StateFlow<DirectAuthState> = _authState.asStateFlow()

    val currentUser: FirebaseUser?
        get() = auth.currentUser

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
        _authState.value = currentUserToState(auth.currentUser)
    }

    @android.annotation.SuppressLint("DiscouragedApi")
    private fun getWebClientId(): String {
        return runCatching {
            val resId = appContext.resources.getIdentifier(
                "default_web_client_id",
                "string",
                appContext.packageName
            )
            if (resId == 0) "" else appContext.getString(resId).trim()
        }.getOrDefault("")
    }

    /**
     * Silent auto sign-in when Direct is opened by a returning user.
     * Never called at app startup before the user visits Direct/MetaTools Users.
     */
    suspend fun attemptAutoSignIn(activityContext: Context): Boolean {
        auth.currentUser?.let {
            _authState.value = currentUserToState(it)
            return true
        }
        val activity = activityContext.findActivity() ?: return false
        val serverClientId = getWebClientId()
        if (serverClientId.isEmpty()) {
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
            val result = credentialManager.getCredential(request = request, context = activity)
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
        } catch (_: NoCredentialException) {
            _authState.value = DirectAuthState.SignedOut
            false
        } catch (_: GetCredentialCancellationException) {
            _authState.value = DirectAuthState.SignedOut
            false
        } catch (_: Exception) {
            _authState.value = DirectAuthState.SignedOut
            false
        }
    }

    /**
     * Interactive Google Sign-In using GetSignInWithGoogleOption.
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        val activity = activityContext.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to open sign-in screen from this context."))
        val serverClientId = getWebClientId()
        if (serverClientId.isEmpty()) {
            val msg = "Google Sign-In client ID is not configured. Please rebuild or check Firebase setup."
            _authState.value = DirectAuthState.Error(msg)
            return Result.failure(IllegalStateException(msg))
        }

        _authState.value = DirectAuthState.Loading
        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val result = credentialManager.getCredential(request = request, context = activity)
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
        } catch (_: GetCredentialCancellationException) {
            _authState.value = currentUserToState(auth.currentUser)
            Result.failure(IllegalStateException("Sign-in canceled."))
        } catch (e: NoCredentialException) {
            val msg = "No Google account found on this device. Add a Google account in device settings and retry."
            _authState.value = DirectAuthState.Error(msg)
            Result.failure(e)
        } catch (e: GoogleIdTokenParsingException) {
            val msg = "Could not verify Google account token. Please try again."
            _authState.value = DirectAuthState.Error(msg)
            Result.failure(e)
        } catch (e: GetCredentialException) {
            val msg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: "Google Sign-In failed. Please try again."
            _authState.value = DirectAuthState.Error(msg)
            Result.failure(e)
        } catch (e: Exception) {
            val msg = e.message?.takeIf { it.isNotBlank() } ?: "Sign-in failed. Please retry."
            _authState.value = DirectAuthState.Error(msg)
            Result.failure(e)
        }
    }

    suspend fun signOut(): Result<Unit> = withContext(NonCancellable) {
        try {
            auth.signOut()
            runCatching {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            }
            _authState.value = DirectAuthState.SignedOut
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
