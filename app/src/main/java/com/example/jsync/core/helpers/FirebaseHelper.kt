package com.example.jsync.core.helpers

import android.content.Context
import android.util.Log
import com.example.jsync.domain.notifications.repos.NotificationRepository
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class FirebaseHelper(
    private val context: Context,
    private val notificationRepository: NotificationRepository
) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    /**
     * Internal handler when FCM issues a new refreshed registration token.
     */
    fun handleNewToken(newToken: String) {

        Log.i(TAG, "Received new refreshed FCM token: $newToken")
        scope.launch {
            val deviceId = DeviceIdHelper.getDeviceId(context)
            notificationRepository.rotateNotificationToken(newToken, deviceId)
                .onFailure { e ->
                    Log.e(TAG, "Failed to rotate notification token: ${e.message}", e)
                }
        }
    }

    companion object {
        private const val TAG = "FirebaseHelper"

        /**
         * Loads the current FCM registration token synchronously within a coroutine scope.
         */
        suspend fun loadFcmTokenSync(): String? {
            return try {
                val token = FirebaseMessaging.getInstance().token.await()
                Log.d(TAG, "Current FCM registration token (sync): $token")
                token
            } catch (e: Exception) {
                Log.e(TAG, "Error loading FCM token synchronously: ${e.message}", e)
                null
            }
        }

        /**
         * Loads the current FCM registration token asynchronously with callbacks.
         */
        fun loadFcmToken(
            onSuccess: (String) -> Unit,
            onError: (Exception) -> Unit = {}
        ) {
            FirebaseMessaging.getInstance().token
                .addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        val exception = task.exception ?: Exception("Failed to fetch FCM registration token")
                        Log.w(TAG, "Fetching FCM registration token failed", exception)
                        onError(exception)
                        return@addOnCompleteListener
                    }

                    val token = task.result
                    Log.d(TAG, "Current FCM registration token: $token")
                    onSuccess(token)
                }
        }

        fun setUserId(userId: String) {
            runCatching {
                FirebaseCrashlytics.getInstance().setUserId(userId)
            }
        }

        fun clearUserId() {
            runCatching {
                FirebaseCrashlytics.getInstance().setUserId("")
            }
        }

        fun recordNonFatal(throwable: Throwable, message: String? = null) {
            runCatching {
                val crashlytics = FirebaseCrashlytics.getInstance()
                if (!message.isNullOrBlank()) {
                    crashlytics.log(message)
                }
                crashlytics.recordException(throwable)
            }
        }
    }
}
