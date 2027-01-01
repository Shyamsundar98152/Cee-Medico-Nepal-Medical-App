package com.example.feature.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.core.common.findActivity
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object GoogleSignInHelper {
    private const val TAG = "GoogleSignInHelper"

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (uid: String, email: String, name: String, photoUrl: String) -> Unit,
        onNoSilentSession: () -> Unit
    ) {
        val current = Firebase.auth.currentUser
        if (current != null) {
            onAuthSuccess(
                current.uid,
                current.email.orEmpty(),
                current.displayName.orEmpty(),
                current.photoUrl?.toString().orEmpty()
            )
            return
        }

        val pendingTask = Firebase.auth.pendingAuthResult
        if (pendingTask != null) {
            scope.launch {
                try {
                    val user = pendingTask.await().user
                    if (user != null) {
                        onAuthSuccess(
                            user.uid,
                            user.email.orEmpty(),
                            user.displayName.orEmpty(),
                            user.photoUrl?.toString().orEmpty()
                        )
                        return@launch
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Pending OAuth sign-in result did not complete: ${e.message}")
                }
                onNoSilentSession()
            }
            return
        }

        val activity = context.findActivity() ?: run {
            onNoSilentSession()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onNoSilentSession()
            return
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val tokenCred = GoogleIdTokenCredential.createFrom(cred.data)
                    val authResult = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(tokenCred.idToken, null))
                        .await()
                    val user = authResult.user
                    if (user != null) {
                        onAuthSuccess(
                            user.uid,
                            user.email.orEmpty(),
                            user.displayName.orEmpty(),
                            user.photoUrl?.toString().orEmpty()
                        )
                    } else {
                        onNoSilentSession()
                    }
                } else {
                    onNoSilentSession()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onNoSilentSession()
            }
        }
    }

    fun signInWithGoogle(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (uid: String, email: String, name: String, photoUrl: String) -> Unit,
        onAuthCancelled: () -> Unit,
        onAuthError: (String) -> Unit
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Google Sign-In without an Activity context.")
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing (default_web_client_id).")
            return
        }

        scope.launch {
            try {
                // 1. Primary native Credential Manager sign-in button flow
                val primaryOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                val primaryReq = GetCredentialRequest.Builder()
                    .addCredentialOption(primaryOption)
                    .build()

                val credentialResult = try {
                    credentialManager.getCredential(activity, primaryReq).credential
                } catch (e: GetCredentialCancellationException) {
                    throw e
                } catch (primaryErr: GetCredentialException) {
                    Log.w(TAG, "Primary GetSignInWithGoogleOption failed (${primaryErr.javaClass.simpleName}): ${primaryErr.message}")
                    // 2. Fallback to GetGoogleIdOption (works on some devices/Play Services builds where SignInWithGoogle fails)
                    val secondaryOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val secondaryReq = GetCredentialRequest.Builder()
                        .addCredentialOption(secondaryOption)
                        .build()
                    try {
                        credentialManager.getCredential(activity, secondaryReq).credential
                    } catch (e: GetCredentialCancellationException) {
                        throw e
                    } catch (secondaryErr: GetCredentialException) {
                        Log.w(TAG, "Secondary GetGoogleIdOption failed (${secondaryErr.javaClass.simpleName}): ${secondaryErr.message}")
                        null
                    }
                }

                if (credentialResult is CustomCredential &&
                    credentialResult.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val tokenCred = GoogleIdTokenCredential.createFrom(credentialResult.data)
                    val authResult = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(tokenCred.idToken, null))
                        .await()
                    val user = authResult.user
                    if (user != null) {
                        onAuthSuccess(
                            user.uid,
                            user.email.orEmpty(),
                            user.displayName.orEmpty(),
                            user.photoUrl?.toString().orEmpty()
                        )
                        return@launch
                    }
                }

                // 3. Fallback to Firebase Auth web OAuth flow (works even when Play Services has no local account
                //    or debug SHA-1 Android OAuth client isn't yet registered in Firebase Console)
                val provider = OAuthProvider.newBuilder("google.com")
                    .addCustomParameter("prompt", "select_account")
                    .build()

                val authResult = Firebase.auth
                    .startActivityForSignInWithProvider(activity, provider)
                    .await()
                val user = authResult.user
                if (user != null) {
                    onAuthSuccess(
                        user.uid,
                        user.email.orEmpty(),
                        user.displayName.orEmpty(),
                        user.photoUrl?.toString().orEmpty()
                    )
                } else {
                    onAuthError("Authentication succeeded but user session was empty.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseAuthException) {
                Log.e(TAG, "Firebase Google Sign-In error [${e.errorCode}]", e)
                val friendly = when (e.errorCode) {
                    "ERROR_USER_CANCELLED", "ERROR_WEB_CONTEXT_CANCELED" -> {
                        onAuthCancelled()
                        return@launch
                    }
                    "ERROR_NETWORK_REQUEST_FAILED" ->
                        "Network error during Google Sign-In. Please check your internet connection."
                    "ERROR_OPERATION_NOT_ALLOWED" ->
                        "Google Sign-In is not enabled in Firebase Authentication settings."
                    else -> e.localizedMessage ?: "Google Sign-In failed (${e.errorCode})."
                }
                onAuthError(friendly)
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                val msg = e.localizedMessage.orEmpty()
                if (msg.contains("cancel", ignoreCase = true)) {
                    onAuthCancelled()
                } else {
                    onAuthError(formatFriendlyCredentialError(e))
                }
            }
        }
    }

    private fun formatFriendlyCredentialError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        return when {
            e is NoCredentialException || raw.contains("28444") || raw.contains("Developer console", ignoreCase = true) ->
                "No Google account or SHA-1 OAuth match was found on this device. Please ensure a Google account is available and retry."
            e is GetCredentialUnsupportedException || e is GetCredentialProviderConfigurationException ->
                "Google Sign-In service is unavailable on this device/emulator. Ensure Google Play Services or a web browser is available."
            raw.isNotBlank() -> raw
            else -> "Google Sign-In failed. Please try again."
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onComplete()
                }
            }
        }
    }
}
