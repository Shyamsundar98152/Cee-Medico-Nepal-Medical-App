package com.example.core.common

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationsHelper {
    const val CHANNEL_EXAMS = "cee_medico_exams"
    const val CHANNEL_DAILY_PYQ = "cee_medico_daily_pyq"
    const val CHANNEL_SUBSCRIPTION = "cee_medico_subscription"
    const val CHANNEL_ANNOUNCEMENTS = "cee_medico_announcements"

    const val EXTRA_DEEP_LINK_ROUTE = "deep_link_route"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_DAILY_PYQ,
                    "Daily PYQ Challenge",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Daily previous year question challenge reminders" },
                NotificationChannel(
                    CHANNEL_EXAMS,
                    "Mock Exams & Schedules",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Upcoming scheduled mock tests and countdown alerts" },
                NotificationChannel(
                    CHANNEL_SUBSCRIPTION,
                    "Subscription & Access",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Subscription approval and expiry reminders" },
                NotificationChannel(
                    CHANNEL_ANNOUNCEMENTS,
                    "Study Materials & Notices",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "New study cards and important medical exam announcements" }
            )
            manager.createNotificationChannels(channels)
        }
    }

    fun showLocalNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        deepLinkRoute: String? = null
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        createChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!deepLinkRoute.isNullOrBlank()) {
                putExtra(EXTRA_DEEP_LINK_ROUTE, deepLinkRoute)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun showUpdateNotification(
        context: Context,
        title: String,
        body: String,
        downloadUrl: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        createChannels(context)
        val openIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(downloadUrl)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_UPDATE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ANNOUNCEMENTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_UPDATE, notification)
    }

    private const val NOTIFICATION_ID_UPDATE = 9001
}
