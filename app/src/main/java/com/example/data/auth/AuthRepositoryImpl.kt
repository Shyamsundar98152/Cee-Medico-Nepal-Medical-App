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
            if (photoUrl.isNotBlank()) profileUpdates["photoUrl"] = photoUrl
            if (!profileSnap.hasChild("role")) profileUpdates["role"] = "student"
            if (!profileSnap.hasChild("createdAt")) profileUpdates["createdAt"] = now
            if (!profileSnap.hasChild("selectedCourse")) {
                profileUpdates["selectedCourse"] = ExamModule.NMCLE.id
            }

            db.getReference(FirebasePaths.userProfilePath(uid))
                .updateChildren(profileUpdates)
                .await()

            // 2. Initialize access node ONCE when absent: users/$uid/access
            //    Rule requires !data.exists(), uid == auth.uid, status == 'demo', and hasChildren(['uid','status','registeredAt'])
            val accessSnap = existing.child("access")
            if (!accessSnap.exists()) {
                val initialAccess = mapOf(
                    "uid" to uid,
                    "status" to "demo",
                    "registeredAt" to now,
                    "demoStartedAt" to now,
                    "demoExpiresAt" to (now + AccessControlEvaluator.ONE_DAY_MILLIS)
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

    override suspend fun signOut() {
        firebaseService.auth.signOut()
    }

    private companion object {
        const val TAG = "AuthRepository"
    }
}
