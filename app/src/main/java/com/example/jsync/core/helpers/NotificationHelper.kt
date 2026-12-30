package com.example.jsync.core.helpers

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.jsync.MainActivity
import com.example.jsync.R

class NotificationHelper(
    private val context: Context
) {

    companion object {
        private const val TAG = "NotificationHelper"
        const val DEFAULT_CHANNEL_ID = "jsync_general_notifications"
        const val DEFAULT_CHANNEL_NAME = "JSync Notifications"
        const val DEFAULT_CHANNEL_DESCRIPTION = "Notifications for room tasks, assignments, and updates"
    }

    fun isNotificationPermissionGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun createNotificationFromData(
        data: Map<String, String>,
        fallbackTitle: String? = null,
        fallbackBody: String? = null
    ) {
        if (!isNotificationPermissionGranted()) {
            Log.w(TAG, "Cannot display notification: POST_NOTIFICATIONS permission not granted")
            return
        }

        val rawTitle = data["title"]?.takeIf { it.isNotBlank() }
            ?: fallbackTitle?.takeIf { it.isNotBlank() }
        val body = data["description"]?.takeIf { it.isNotBlank() }
            ?: data["body"]?.takeIf { it.isNotBlank() }
            ?: data["message"]?.takeIf { it.isNotBlank() }
            ?: fallbackBody?.takeIf { it.isNotBlank() }
            ?: ""

        if (rawTitle == null && body.isBlank()) {
            Log.d(TAG, "Skipping notification creation: empty title and body")
            return
        }

        val title = rawTitle ?: context.getString(R.string.app_name)
        val channelId = data["channelId"]?.takeIf { it.isNotBlank() } ?: DEFAULT_CHANNEL_ID
        val channelName = data["channelName"]?.takeIf { it.isNotBlank() } ?: DEFAULT_CHANNEL_NAME

        ensureNotificationChannel(channelId, channelName)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data.forEach { (key, value) ->
                putExtra(key, value)
            }
        }

        val notificationId = data["notificationId"]?.toIntOrNull()
            ?: (System.currentTimeMillis() % Int.MAX_VALUE).toInt()

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    private fun ensureNotificationChannel(channelId: String, channelName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(
                    channelId,
                    channelName,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = DEFAULT_CHANNEL_DESCRIPTION
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}
