package com.example.jsync.data.notifications.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.domain.notifications.repos.NotificationRepository
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class NotificationRepoImpl(
    private val manageToken: manageToken,
    private val tokenAuthenticator: TokenAuthenticator
) : NotificationRepository {

    private val client = GetClient.getClient(
        connectionTimeout = 70_000L,
        requestTimeout = 70_000L,
        socketTimeout = 70_000L
    )

    override suspend fun rotateNotificationToken(token: String, deviceId: String): Result<Boolean> {
        val normalizedDeviceId = deviceId.trim()
        if (normalizedDeviceId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Device ID cannot be empty."))
        }
        return try {
            RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                try {
                    val accessToken = manageToken.getAccessToken() ?: ""
                    val response = client.post("/rotate_notification_token") {
                        header("Authorization", "Bearer $accessToken")
                        contentType(ContentType.Application.Json)
                        setBody(RotateNotificationTokenRequest(token = token, deviceId = normalizedDeviceId))
                    }
                    if (response.status.isSuccess()) {
                        Result.success(true)
                    } else {
                        Result.failure(RetryRequest.fromErrorResponse(response, "Failed to update notification token"))
                    }
                } catch (e: Exception) {
                    Result.failure(RetryRequest.toRepoException(e, "Failed to update notification token"))
                }
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to update notification token")
            Log.e("NotificationRepoImpl", "Error rotating notification token: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }
}

@Serializable
private data class RotateNotificationTokenRequest(
    val token: String,
    @SerialName("device_id")
    val deviceId: String
)
