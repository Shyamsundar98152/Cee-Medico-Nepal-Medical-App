package com.example.data.subscription

import android.util.Log
import android.net.Uri
import com.example.core.firebase.FirebasePaths
import com.example.core.firebase.FirebaseService
import com.example.core.firebase.RtdbMapper
import com.example.domain.model.PaymentConfig
import com.example.domain.model.PaymentRequestRecord
import com.example.domain.model.SubscriptionPlan
import com.example.domain.repository.SubscriptionRepository
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SubscriptionRepositoryImpl(
    private val firebaseService: FirebaseService
) : SubscriptionRepository {

    override suspend fun fetchPaymentConfig(): Result<PaymentConfig> {
        return try {
            val snap = firebaseService.database
                .getReference(FirebasePaths.PAYMENT_CONFIG)
                .get()
                .await()
            Result.success(RtdbMapper.parsePaymentConfig(snap))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Using fallback payment instructions: ${e.message}")
            Result.success(PaymentConfig())
        }
    }

    override fun observeUserPaymentRequests(uid: String): Flow<List<PaymentRequestRecord>> = callbackFlow {
        val ref = firebaseService.database.getReference(FirebasePaths.PAYMENT_REQUESTS)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(RtdbMapper.parsePaymentRequests(snapshot, uid))
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Payment requests listener cancelled: ${error.message}")
                trySend(emptyList())
            }
        }
        ref.orderByChild("userId").equalTo(uid).addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun submitPaymentRequest(
        uid: String,
        email: String,
        plan: SubscriptionPlan,
        referenceCode: String,
        screenshotUri: Uri?
    ): Result<PaymentRequestRecord> {
        return try {
            require(referenceCode.isNotBlank() || screenshotUri != null) {
                "Please provide an eSewa transaction reference or payment screenshot."
            }
            val requestId = "pay_${uid.take(8)}_${UUID.randomUUID().toString().take(8)}"
            var uploadedScreenshotUrl = ""
            if (screenshotUri != null) {
                val storageRef = firebaseService.storage.reference
                    .child("payment_screenshots/$uid/$requestId.jpg")
                storageRef.putFile(screenshotUri).await()
                uploadedScreenshotUrl = storageRef.downloadUrl.await().toString()
            }

            val now = System.currentTimeMillis()
            val payload = mapOf(
                "id" to requestId,
                "userId" to uid,
                "userEmail" to email,
                "planId" to plan.id,
                "planName" to plan.title,
                "durationDays" to plan.durationDays,
                "amountNpr" to plan.priceNpr,
                "referenceCode" to referenceCode.trim(),
                "screenshotUrl" to uploadedScreenshotUrl,
                "status" to "pending",
                "submittedAtMillis" to now
            )

            val db = firebaseService.database
            db.getReference("${FirebasePaths.PAYMENT_REQUESTS}/$requestId")
                .setValue(payload)
                .await()

            // Mark user's pending payment reference without touching approved/expiry fields
            db.getReference(FirebasePaths.userRootPath(uid)).updateChildren(
                mapOf(
                    "subscriptionStatus" to "pending",
                    "pendingPaymentId" to requestId,
                    "pendingPlanName" to plan.title
                )
            ).await()

            Result.success(
                PaymentRequestRecord(
                    id = requestId,
                    userId = uid,
                    userEmail = email,
                    planId = plan.id,
                    planName = plan.title,
                    amountNpr = plan.priceNpr,
                    referenceCode = referenceCode.trim(),
                    screenshotUrl = uploadedScreenshotUrl,
                    status = "pending",
                    submittedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to submit eSewa payment request", e)
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "SubscriptionRepo"
    }
}
