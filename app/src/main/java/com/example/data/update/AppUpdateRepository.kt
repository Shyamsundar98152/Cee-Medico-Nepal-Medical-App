package com.example.data.update

import android.util.Log
import com.example.BuildConfig
import com.example.core.firebase.FirebasePaths
import com.example.core.firebase.FirebaseService
import com.example.core.firebase.RtdbMapper
import com.example.domain.model.AppUpdateConfig
import com.example.domain.model.AppUpdateEvaluator
import com.example.domain.model.AppUpdateStatus
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AppUpdateRepository(
    private val firebaseService: FirebaseService
) {
    /**
     * Observes admin-configured app version in Firebase Realtime Database (`appConfig`).
     * Falls back to `app_version` if `appConfig` does not contain a version config.
     */
    fun observeUpdateStatus(
        currentVersionName: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): Flow<AppUpdateStatus> = callbackFlow {
        val db = firebaseService.database
        val configRef = db.getReference(FirebasePaths.APP_CONFIG)
        val legacyRef = db.getReference(FirebasePaths.APP_VERSION_LEGACY)

        var latestFromConfig: AppUpdateConfig? = null
        var latestFromLegacy: AppUpdateConfig? = null
        var configLoaded = false
        var legacyLoaded = false

        fun emitEvaluated() {
            val chosen = latestFromConfig ?: latestFromLegacy
            if (chosen != null) {
                trySend(AppUpdateEvaluator.evaluate(chosen, currentVersionName, currentVersionCode))
            } else if (configLoaded || legacyLoaded) {
                trySend(AppUpdateStatus.UpToDate)
            }
        }

        val configListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                latestFromConfig = RtdbMapper.parseAppUpdateConfig(snapshot)
                configLoaded = true
                emitEvaluated()
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Unable to read ${FirebasePaths.APP_CONFIG}: ${error.message}")
                configLoaded = true
                emitEvaluated()
            }
        }

        val legacyListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                latestFromLegacy = RtdbMapper.parseAppUpdateConfig(snapshot)
                legacyLoaded = true
                emitEvaluated()
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Unable to read ${FirebasePaths.APP_VERSION_LEGACY}: ${error.message}")
                legacyLoaded = true
                emitEvaluated()
            }
        }

        configRef.addValueEventListener(configListener)
        legacyRef.addValueEventListener(legacyListener)

        awaitClose {
            configRef.removeEventListener(configListener)
            legacyRef.removeEventListener(legacyListener)
        }
    }

    suspend fun checkForUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): AppUpdateStatus {
        return try {
            val db = firebaseService.database
            val primarySnap = runCatching {
                db.getReference(FirebasePaths.APP_CONFIG).get().await()
            }.getOrNull()
            val primaryCfg = primarySnap?.let { RtdbMapper.parseAppUpdateConfig(it) }
            if (primaryCfg != null) {
                return AppUpdateEvaluator.evaluate(primaryCfg, currentVersionName, currentVersionCode)
            }

            val legacySnap = runCatching {
                db.getReference(FirebasePaths.APP_VERSION_LEGACY).get().await()
            }.getOrNull()
            val legacyCfg = legacySnap?.let { RtdbMapper.parseAppUpdateConfig(it) }
            if (legacyCfg != null) {
                return AppUpdateEvaluator.evaluate(legacyCfg, currentVersionName, currentVersionCode)
            }

            AppUpdateStatus.UpToDate
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Version check failed: ${e.message}")
            AppUpdateStatus.CheckUnavailable(e.localizedMessage ?: "Unable to check app version right now.")
        }
    }

    private companion object {
        const val TAG = "AppUpdateRepository"
    }
}
