package com.example.core.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage

class FirebaseService {
    val auth: FirebaseAuth by lazy { Firebase.auth }

    val database: FirebaseDatabase by lazy {
        val instance = try {
            FirebaseDatabase.getInstance(FirebasePaths.DATABASE_URL)
        } catch (e: Exception) {
            Log.w(TAG, "Fallback to default FirebaseDatabase instance", e)
            FirebaseDatabase.getInstance()
        }
        try {
            instance.setPersistenceEnabled(true)
        } catch (e: Exception) {
            Log.d(TAG, "RTDB persistence already initialized or unavailable: ${e.message}")
        }
        instance
    }

    val storage: FirebaseStorage by lazy { Firebase.storage }

    fun requireUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Authentication required before accessing Firebase data.")
    }

    private companion object {
        const val TAG = "FirebaseService"
    }
}
