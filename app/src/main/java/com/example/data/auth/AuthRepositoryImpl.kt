package com.example.data.auth

import android.util.Log
import com.example.core.firebase.FirebasePaths
import com.example.core.firebase.FirebaseService
import com.example.core.firebase.RtdbMapper
import com.example.domain.model.AccessControlEvaluator
import com.example.domain.model.ExamModule
import com.example.domain.model.UserProfile
import com.example.domain.repository.AuthRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AuthRepositoryImpl(
    private val firebaseService: FirebaseService
) : AuthRepository {

    override val authUserIdFlow: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.uid)
        }
        firebaseService.auth.addAuthStateListener(listener)
        trySend(firebaseService.auth.currentUser?.uid)
        awaitClose { firebaseService.auth.removeAuthStateListener(listener) }
    }

    override fun observeUserProfile(uid: String): Flow<Result<UserProfile>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(Result.failure(IllegalStateException("User not signed in")))
            close()
            return@callbackFlow
        }
        val ref = firebaseService.database.getReference(FirebasePaths.userRootPath(uid))
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val firebaseUser = firebaseService.auth.currentUser
                val parsed = RtdbMapper.parseUserProfile(
                    uid = uid,
                    email = firebaseUser?.email.orEmpty(),
                    name = firebaseUser?.displayName.orEmpty(),
                    photoUrl = firebaseUser?.photoUrl?.toString().orEmpty(),
                    snapshot = snapshot
                )
                trySend(Result.success(parsed))
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "User profile listener cancelled: ${error.message}")
                trySend(Result.failure(error.toException()))
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun ensureUserDocumentOnLogin(
        uid: String,
        email: String,
        displayName: String,
        photoUrl: String
    ): Result<Unit> {
        return try {
            val ref = firebaseService.database.getReference(FirebasePaths.userRootPath(uid))
            val existing = ref.get().await()
            val now = System.currentTimeMillis()
            if (!existing.exists()) {
                val initial = mapOf(
                    "uid" to uid,
                    "email" to email,
                    "name" to displayName,
                    "photoUrl" to photoUrl,
                    "role" to "student",
                    "approved" to false,
                    "blocked" to false,
                    "subscriptionStatus" to "demo",
                    "demoStartedAt" to now,
                    "demoExpiresAt" to (now + AccessControlEvaluator.ONE_DAY_MILLIS),
                    "createdAt" to now,
                    "lastActiveAt" to now
                )
                try {
                    ref.setValue(initial).await()
                } catch (writeErr: Exception) {
                    if (writeErr is CancellationException) throw writeErr
                    Log.w(TAG, "Full user doc write restricted, trying basic profile fields", writeErr)
                    val safeProfile = mapOf(
                        "uid" to uid,
                        "email" to email,
                        "name" to displayName,
                        "photoUrl" to photoUrl,
                        "demoStartedAt" to now,
                        "demoExpiresAt" to (now + AccessControlEvaluator.ONE_DAY_MILLIS),
                        "createdAt" to now,
                        "lastActiveAt" to now
                    )
                    ref.updateChildren(safeProfile).await()
                }
            } else {
                // Only refresh non-privileged metadata; never overwrite approved/subscription/blocked fields
                val updates = mutableMapOf<String, Any>(
                    "lastActiveAt" to now
                )
                if (email.isNotBlank()) updates["email"] = email
                if (displayName.isNotBlank()) updates["name"] = displayName
                if (photoUrl.isNotBlank()) updates["photoUrl"] = photoUrl
                if (!existing.hasChild("demoStartedAt") && !existing.hasChild("createdAt")) {
                    updates["demoStartedAt"] = now
                    updates["demoExpiresAt"] = now + AccessControlEvaluator.ONE_DAY_MILLIS
                }
                ref.updateChildren(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sync user profile on login", e)
            Result.failure(e)
        }
    }

    override suspend fun updateSelectedModule(uid: String, module: ExamModule): Result<Unit> {
        return try {
            val ref = firebaseService.database.getReference(FirebasePaths.userRootPath(uid))
            ref.child("selectedModule").setValue(module.id).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update selectedModule in RTDB", e)
            Result.failure(e)
        }
    }

    override suspend fun signOut() {
        firebaseService.auth.signOut()
    }

    private companion object {
        const val TAG = "AuthRepository"
    }
}
