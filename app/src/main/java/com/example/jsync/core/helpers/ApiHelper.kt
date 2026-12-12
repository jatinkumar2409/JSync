package com.example.jsync.core.helpers

import android.util.Log
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ServerResponseException
import kotlinx.coroutines.delay

object RetryRequest {

    fun isRetriableError(error: Throwable?): Boolean {
        if (error == null) return false
        val message = error.message?.lowercase() ?: ""

        // Non-retriable HTTP status codes (e.g. 400 Bad Request, 403 Forbidden, 404 Not Found, 409 Conflict, 422 Unprocessable Entity)
        if (message.contains("422") ||
            message.contains("409") ||
            message.contains("400") ||
            message.contains("404") ||
            message.contains("403")
        ) {
            return false
        }

        return when (error) {
            is ClientRequestException -> {
                val status = error.response.status.value
                // 401 Unauthorized is retriable via token rotation; 408 Request Timeout is retriable.
                status == 401 || status == 408
            }
            is ServerResponseException -> true
            is HttpRequestTimeoutException,
            is java.net.SocketTimeoutException,
            is java.net.UnknownHostException,
            is java.io.IOException -> true
            else -> {
                message.contains("timeout") ||
                        message.contains("connection") ||
                        message.contains("network") ||
                        message.contains("unauthorized") ||
                        message.contains("401") ||
                        message.contains("500") ||
                        message.contains("502") ||
                        message.contains("503") ||
                        message.contains("504")
            }
        }
    }

    suspend fun <T> callWithRetry(
        authenticator: TokenAuthenticator,
        maxRetries: Int = 3,
        initialDelay: Long = 1000L,
        block: suspend () -> T
    ): T {
        var retries = 0
        var delayTime = initialDelay

        while (true) {
            val (value, error) = try {
                val result = block()
                val err = (result as? Result<*>)?.exceptionOrNull()
                Pair(result, err)
            } catch (e: Throwable) {
                Pair(null, e)
            }

            // Return immediately on success
            if (error == null && value != null) {
                return value
            }

            // Check HTTP status code for 401 Unauthorized
            val statusCode = (error as? ClientRequestException)?.response?.status?.value
            if (statusCode == 401 || error?.message?.contains("401") == true) {
                Log.d("RetryRequest", "401 status code detected. Rotating token...")
                try {
                    val newToken = authenticator.rotateAccessToken()
                    if (newToken.isNotEmpty()) {
                        retries++
                        delay(delayTime)
                        delayTime *= 2
                        continue
                    }
                } catch (e: Exception) {
                    Log.e("RetryRequest", "Token rotation failed: ${e.message}")
                }
            }

            // Check if error is non-retriable (e.g. 422, 409, 400, 404, 403)
            if (!isRetriableError(error)) {
                Log.w("RetryRequest", "Non-retriable error encountered (${error?.message}). Halting retries immediately.")
                return value ?: throw (error ?: Exception("Request failed"))
            }

            if (retries >= maxRetries) {
                return value ?: throw (error ?: Exception("Request failed"))
            }

            retries++
            delay(delayTime)
            delayTime *= 2
        }
    }
}
