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
            val db = firebaseService.database
            val userRef = db.getReference(FirebasePaths.userRootPath(uid))
            val existing = userRef.get().await()
            val now = System.currentTimeMillis()

            // 1. Update writable profile node: users/$uid/profile
            val profileSnap = existing.child("profile")
            val profileUpdates = mutableMapOf<String, Any>(
                "uid" to uid,
                "lastActiveAt" to now
            )
            if (email.isNotBlank()) profileUpdates["email"] = email
            if (displayName.isNotBlank()) {
                profileUpdates["name"] = displayName
                profileUpdates["displayName"] = displayName
            }
            if (photoUrl.isNotBlank()) {
                profileUpdates["photoUrl"] = photoUrl
                profileUpdates["photoURL"] = photoUrl
            }
            if (!profileSnap.hasChild("role")) profileUpdates["role"] = "student"
            if (!profileSnap.hasChild("createdAt")) profileUpdates["createdAt"] = now

            db.getReference(FirebasePaths.userProfilePath(uid))
                .updateChildren(profileUpdates)
                .await()

            // 2. Initialize access node ONCE when absent: users/$uid/access
            //    Rule requires !data.exists(), uid == auth.uid, status == 'demo', and hasChildren(['uid','status','registeredAt'])
            val accessSnap = existing.child("access")
            if (!accessSnap.exists()) {
                val demoExpires = now + AccessControlEvaluator.ONE_DAY_MILLIS
                val initialAccess = mapOf(
                    "uid" to uid,
                    "name" to displayName.ifBlank { "Student" },
                    "email" to email,
                    "status" to "demo",
                    "plan" to "1-Day Free Demo",
                    "registeredAt" to now,
                    "demoStartedAt" to now,
                    "demoExpiresAt" to demoExpires,
                    "expiresAt" to demoExpires
                )
                db.getReference(FirebasePaths.userAccessPath(uid))
                    .setValue(initialAccess)
                    .await()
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
            firebaseService.database
                .getReference(FirebasePaths.userSelectedCoursePath(uid))
                .setValue(module.id)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update selectedCourse in RTDB", e)
            Result.failure(e)
        }
    }

    override suspend fun updatePublicName(uid: String, publicName: String): Result<Unit> {
        val clean = publicName.trim().replace(Regex("\\s+"), " ")
        if (clean.length < 2 || clean.length > 24) {
            return Result.failure(IllegalArgumentException("Choose a public name between 2 and 24 characters."))
        }
        return try {
            val db = firebaseService.database
            db.getReference(FirebasePaths.userPublicNamePath(uid))
                .setValue(clean)
                .await()

            // Replace old displayed names in user's existing leaderboard rows where owner-write is allowed.
            runCatching {
                val lbSnap = db.getReference(FirebasePaths.LEADERBOARD)
                    .orderByChild("uid")
                    .equalTo(uid)
                    .get()
                    .await()
                val updates = mutableMapOf<String, Any>()
                for (child in lbSnap.children) {
                    val key = child.key ?: continue
                    updates["$key/name"] = clean
                }
                if (updates.isNotEmpty()) {
                    db.getReference(FirebasePaths.LEADERBOARD).updateChildren(updates).await()
                }
            }.onFailure { err ->
                Log.w(TAG, "Partial update: could not update historical leaderboard rows", err)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update publicName", e)
            Result.failure(e)
        }
    }

    override suspend fun deleteUserAccountData(uid: String): Result<Unit> {
        return try {
            val db = firebaseService.database
            runCatching {
                val lbSnap = db.getReference(FirebasePaths.LEADERBOARD)
                    .orderByChild("uid")
                    .equalTo(uid)
                    .get()
                    .await()
                val lbUpdates = mutableMapOf<String, Any?>()
                for (child in lbSnap.children) {
                    val key = child.key ?: continue
                    lbUpdates[key] = null
                }
                if (lbUpdates.isNotEmpty()) {
                    db.getReference(FirebasePaths.LEADERBOARD).updateChildren(lbUpdates).await()
                }
            }
            runCatching {
                db.getReference(FirebasePaths.studentStudyProgressPath(uid)).removeValue().await()
            }
            db.getReference(FirebasePaths.userRootPath(uid)).removeValue().await()

            // Attempt to delete Firebase Auth user; if re-auth required, still sign out cleanly.
            runCatching {
                firebaseService.auth.currentUser?.delete()?.await()
            }
            firebaseService.auth.signOut()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete user account data", e)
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
