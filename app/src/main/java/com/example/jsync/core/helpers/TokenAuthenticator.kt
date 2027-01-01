package com.example.jsync.core.helpers

import android.util.Log
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.isSuccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TokenAuthenticator(
    private val manageToken: manageToken
) {
    private val mutex = Mutex()
    private val client = GetClient.getClient(
        connectionTimeout = 32_000L, requestTimeout = 35_000L, socketTimeout = 35_000L
    )

    suspend fun rotateAccessToken(): String {
        val currentAccess = manageToken.getAccessToken() ?: ""

        return mutex.withLock {
            val latestAccess = manageToken.getAccessToken() ?: ""
            // Double-Check Pattern: If another concurrent request already rotated the token, return the new token immediately
            if (latestAccess.isNotBlank() && latestAccess != currentAccess) {
                Log.d("TokenAuthenticator", "Token was already rotated by a concurrent request. Reusing new token.")
                return@withLock latestAccess
            }

            Log.d("TokenAuthenticator", "Rotating access token via /refresh_token...")
            val refreshToken = manageToken.getRefreshToken() ?: ""
            if (refreshToken.trim().isEmpty()) {
                throw Exception("Refresh token not found")
            }

            try {
                val response = client.get("/refresh_token") {
                    header("Authorization", "Bearer $refreshToken")
                }
                if (response.status.isSuccess()) {
                    val body: Map<String, String> = response.body()
                    val newAccessToken = body["new_token"] ?: run {
                        throw Exception("New access token not found in response")
                    }
                    Log.d("TokenAuthenticator", "Access token rotated successfully with $newAccessToken")
                    manageToken.saveTokens(access = newAccessToken, refresh = refreshToken)
                    newAccessToken
                } else {
                    val error = RetryRequest.fromErrorResponse(response, "Failed to rotate token")
                    Log.e("TokenAuthenticator", "Failed to rotate access token: ${error.message}")
                    throw error
                }
            } catch (e: Exception) {
                val mapped = RetryRequest.toRepoException(e, "Failed to rotate token")
                Log.e("TokenAuthenticator", "Error rotating access token: ${mapped.message}")
                throw mapped
            }
        }
    }
}
