package com.example.feature.auth

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import java.security.MessageDigest
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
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
    private const val AUTO_CANCEL_THRESHOLD_MS = 1800L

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
            signInWithGoogleWeb(context, scope, onAuthSuccess, onAuthCancelled, onAuthError)
            return
        }

        scope.launch {
            try {
                // Recover any pending browser OAuth sign-in result first
                val pendingTask = Firebase.auth.pendingAuthResult
                if (pendingTask != null) {
                    val pendingUser = runCatching { pendingTask.await().user }.getOrNull()
                    if (pendingUser != null) {
                        onAuthSuccess(
                            pendingUser.uid,
                            pendingUser.email.orEmpty(),
                            pendingUser.displayName.orEmpty(),
                            pendingUser.photoUrl?.toString().orEmpty()
                        )
                        return@launch
                    }
                }

                // 1. Primary native Credential Manager sign-in button flow
                var userExplicitlyCancelled = false
                val primaryOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                val primaryReq = GetCredentialRequest.Builder()
                    .addCredentialOption(primaryOption)
                    .build()

                val primaryStart = SystemClock.elapsedRealtime()
                val primaryCred: Credential? = try {
                    credentialManager.getCredential(activity, primaryReq).credential
                } catch (e: GetCredentialCancellationException) {
                    val elapsed = SystemClock.elapsedRealtime() - primaryStart
                    Log.w(TAG, "Primary Credential Manager cancelled after ${elapsed}ms: ${e.message}")
                    if (elapsed >= AUTO_CANCEL_THRESHOLD_MS) {
                        userExplicitlyCancelled = true
                    }
                    null
                } catch (primaryErr: GetCredentialException) {
                    Log.w(TAG, "Primary GetSignInWithGoogleOption failed (${primaryErr.javaClass.simpleName}): ${primaryErr.message}")
                    null
                }

                if (userExplicitlyCancelled) {
                    onAuthCancelled()
                    return@launch
                }

                // 2. Fallback to GetGoogleIdOption if primary did not yield a credential
                val credentialResult: Credential? = primaryCred ?: run {
                    val secondaryOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val secondaryReq = GetCredentialRequest.Builder()
                        .addCredentialOption(secondaryOption)
                        .build()
                    val secondaryStart = SystemClock.elapsedRealtime()
                    try {
                        credentialManager.getCredential(activity, secondaryReq).credential
                    } catch (e: GetCredentialCancellationException) {
                        val elapsed = SystemClock.elapsedRealtime() - secondaryStart
                        Log.w(TAG, "Secondary Credential Manager cancelled after ${elapsed}ms: ${e.message}")
                        if (elapsed >= AUTO_CANCEL_THRESHOLD_MS) {
                            userExplicitlyCancelled = true
                        }
                        null
                    } catch (secondaryErr: GetCredentialException) {
                        Log.w(TAG, "Secondary GetGoogleIdOption failed (${secondaryErr.javaClass.simpleName}): ${secondaryErr.message}")
                        null
                    }
                }

                if (userExplicitlyCancelled) {
                    onAuthCancelled()
                    return@launch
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

                // 3. Automatic fallback to Firebase Auth web OAuth flow (works even when Play Services
                //    Credential Manager fails, auto-cancels due to unregistered debug SHA-1, or has no local account)
                launchFirebaseGoogleWebOAuth(activity, onAuthSuccess, onAuthCancelled, onAuthError)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseAuthException) {
                handleFirebaseAuthException(context, e, onAuthCancelled, onAuthError)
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

    fun signInWithGoogleWeb(
        context: Context,
        scope: CoroutineScope,
        onAuthSuccess: (uid: String, email: String, name: String, photoUrl: String) -> Unit,
        onAuthCancelled: () -> Unit,
        onAuthError: (String) -> Unit
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Google Sign-In without an Activity context.")
            return
        }
        scope.launch {
            try {
                launchFirebaseGoogleWebOAuth(activity, onAuthSuccess, onAuthCancelled, onAuthError)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseAuthException) {
                handleFirebaseAuthException(context, e, onAuthCancelled, onAuthError)
            } catch (e: Exception) {
                Log.e(TAG, "Browser Google Sign-In failed", e)
                val msg = e.localizedMessage.orEmpty()
                if (msg.contains("cancel", ignoreCase = true)) {
                    onAuthCancelled()
                } else {
                    onAuthError(formatFriendlyCredentialError(e))
                }
            }
        }
    }

    private suspend fun launchFirebaseGoogleWebOAuth(
        activity: android.app.Activity,
        onAuthSuccess: (uid: String, email: String, name: String, photoUrl: String) -> Unit,
        onAuthCancelled: () -> Unit,
        onAuthError: (String) -> Unit
    ) {
        val pending = Firebase.auth.pendingAuthResult
        if (pending != null) {
            val pendingUser = runCatching { pending.await().user }.getOrNull()
            if (pendingUser != null) {
                onAuthSuccess(
                    pendingUser.uid,
                    pendingUser.email.orEmpty(),
                    pendingUser.displayName.orEmpty(),
                    pendingUser.photoUrl?.toString().orEmpty()
                )
                return
            }
        }

        val provider = OAuthProvider.newBuilder("google.com")
            .setScopes(listOf("email", "profile"))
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
    }

    private fun handleFirebaseAuthException(
        context: Context,
        e: FirebaseAuthException,
        onAuthCancelled: () -> Unit,
        onAuthError: (String) -> Unit
    ) {
        Log.e(TAG, "Firebase Google Sign-In error [${e.errorCode}]", e)
        when (e.errorCode) {
            "ERROR_USER_CANCELLED", "ERROR_WEB_CONTEXT_CANCELED" -> onAuthCancelled()
            "ERROR_NETWORK_REQUEST_FAILED" ->
                onAuthError("Network error during Google Sign-In. Please check your internet connection.")
            "ERROR_OPERATION_NOT_ALLOWED" ->
                onAuthError("Google Sign-In is not enabled in Firebase Authentication settings.")
            "ERROR_INVALID_CERT_HASH" -> {
                val sha1 = readAppSigningSha1(context)
                val shaLine = if (!sha1.isNullOrBlank()) "\n\nSHA-1: $sha1" else ""
                onAuthError(
                    "This app build's signing certificate (SHA-1) is not registered in Firebase Console for package '${context.packageName}'. " +
                        "Add it under Project Settings → Your Apps → Add fingerprint, then wait 1–2 minutes and try again.$shaLine"
                )
            }
            else -> onAuthError(e.localizedMessage ?: "Google Sign-In failed (${e.errorCode}).")
        }
    }

    @Suppress("DEPRECATION")
    private fun readAppSigningSha1(context: Context): String? {
        return try {
            val pm = context.packageManager
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = pkgInfo.signingInfo
                val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            }
            certBytes?.let { bytes ->
                MessageDigest.getInstance("SHA-1")
                    .digest(bytes)
                    .joinToString(":") { "%02X".format(it) }
            }
        } catch (ex: Exception) {
            Log.w(TAG, "Unable to read signing certificate SHA-1: ${ex.message}")
            null
        }
    }

    private fun formatFriendlyCredentialError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        return when {
            e is NoCredentialException || raw.contains("28444") || raw.contains("Developer console", ignoreCase = true) ->
                "No Google account or SHA-1 OAuth match was found on this device. Try 'Sign in via Browser (Google)' below."
            e is GetCredentialUnsupportedException || e is GetCredentialProviderConfigurationException ->
                "Native Google Sign-In is unavailable on this device. Use 'Sign in via Browser (Google)' below."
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
