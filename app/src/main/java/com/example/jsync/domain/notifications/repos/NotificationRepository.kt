package com.example.jsync.domain.notifications.repos

interface NotificationRepository {
    suspend fun rotateNotificationToken(token: String, deviceId: String): Result<Boolean>
}
