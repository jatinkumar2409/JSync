package com.example.jsync.data.firebase

import android.util.Log
import com.example.jsync.core.helpers.FirebaseHelper
import com.example.jsync.core.helpers.NotificationHelper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import org.koin.android.ext.android.inject

class FirebaseMessageService : FirebaseMessagingService() {

    private val firebaseHelper: FirebaseHelper by inject()
    private val notificationHelper: NotificationHelper by inject()

    companion object {
        private const val TAG = "FirebaseMessageService"
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "Refreshed FCM token: $token")
        firebaseHelper.handleNewToken(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "From: ${remoteMessage.from}")

        // Check if message contains a data payload
        if (remoteMessage.data.isNotEmpty()) {
            Log.d(TAG, "Message data payload: ${remoteMessage.data}")
        }

        // Check if message contains a notification payload
        remoteMessage.notification?.let { notification ->
            Log.d(TAG, "Message Notification Title: ${notification.title}, Body: ${notification.body}")
        }

        notificationHelper.createNotificationFromData(
            data = remoteMessage.data,
            fallbackTitle = remoteMessage.notification?.title,
            fallbackBody = remoteMessage.notification?.body
        )
    }
}
