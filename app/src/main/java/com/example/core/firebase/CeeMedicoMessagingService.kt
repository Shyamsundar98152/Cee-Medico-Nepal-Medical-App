package com.example.core.firebase

import android.util.Log
import com.example.core.common.NotificationsHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class CeeMedicoMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        val uid = Firebase.auth.currentUser?.uid ?: return
        try {
            com.google.firebase.database.FirebaseDatabase
                .getInstance(FirebasePaths.DATABASE_URL)
                .getReference("${FirebasePaths.userProfilePath(uid)}/fcmToken")
                .setValue(token)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to persist FCM token", e)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val type = message.data["type"] ?: "announcement"
        val channel = when (type) {
            "daily_pyq" -> NotificationsHelper.CHANNEL_DAILY_PYQ
            "exam_schedule", "mock_exam" -> NotificationsHelper.CHANNEL_EXAMS
            "subscription", "payment" -> NotificationsHelper.CHANNEL_SUBSCRIPTION
            else -> NotificationsHelper.CHANNEL_ANNOUNCEMENTS
        }
        val title = message.notification?.title ?: message.data["title"] ?: "CEE Medico Nepal"
        val body = message.notification?.body ?: message.data["body"] ?: "New study update available."
        val route = message.data["route"] ?: when (type) {
            "daily_pyq" -> "daily_pyq"
            "exam_schedule" -> "schedule"
            "subscription" -> "subscription"
            else -> "dashboard"
        }

        NotificationsHelper.showLocalNotification(
            context = applicationContext,
            channelId = channel,
            notificationId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
            title = title,
            body = body,
            deepLinkRoute = route
        )
    }

    private companion object {
        const val TAG = "CeeMedicoFCM"
    }
}
