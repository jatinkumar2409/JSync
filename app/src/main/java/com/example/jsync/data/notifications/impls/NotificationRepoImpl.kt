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
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable

class NotificationRepoImpl(
    private val manageToken: manageToken,
    private val tokenAuthenticator: TokenAuthenticator
) : NotificationRepository {

    private val client = GetClient.getClient(
        connectionTimeout = 30_000L,
        requestTimeout = 30_000L,
        socketTimeout = 30_000L
    )

    override suspend fun rotateNotificationToken(token: String): Result<Boolean> {
        return try {
            RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                val accessToken = manageToken.getAccessToken() ?: ""
                val response = client.post("/rotate_notification_token") {
                    header("Authorization", "Bearer $accessToken")
                    contentType(ContentType.Application.Json)
                    setBody(RotateNotificationTokenRequest(token = token))
                }
                if (response.status.isSuccess()) {
                    Result.success(true)
                } else {
                    val errorText = response.bodyAsText()
                    Result.failure(Exception("HTTP ${response.status.value}: $errorText"))
                }
            }
        } catch (e: Exception) {
            Log.e("NotificationRepoImpl", "Error rotating notification token: ${e.message}", e)
            Result.failure(e)
        }
    }
}

@Serializable
private data class RotateNotificationTokenRequest(
    val token: String
)
