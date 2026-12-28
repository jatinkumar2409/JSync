package com.example.jsync.core.helpers

import android.util.Log
import com.example.jsync.data.models.ApiErrorException
import com.example.jsync.data.models.ErrorResponse
import com.example.jsync.data.models.FastApiValidationErrorResponse
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json

object RetryRequest {

    private val errorJson = Json { ignoreUnknownKeys = true }

    fun parseErrorBodyMessage(
        statusCode: Int,
        rawBody: String,
        fallbackMessage: String = "Request failed ($statusCode)",
    ): String {
        if (statusCode == HttpStatusCode.Conflict.value) {
            return rawBody.ifBlank { fallbackMessage }
        }
        if (rawBody.isBlank()) return fallbackMessage

        val parsed = runCatching { errorJson.decodeFromString<ErrorResponse>(rawBody) }.getOrNull()
        parsed?.message?.takeIf { it.isNotBlank() }?.let { return it }

        if (statusCode == HttpStatusCode.UnprocessableEntity.value) {
            val validationMessage = runCatching {
                errorJson.decodeFromString<FastApiValidationErrorResponse>(rawBody)
                    .detail
                    .mapNotNull { it.msg.takeIf(String::isNotBlank) }
                    .joinToString(separator = "\n")
            }.getOrNull()
            if (!validationMessage.isNullOrBlank()) return validationMessage
        }

        parsed?.detail?.takeIf { it.isNotBlank() }?.let { return it }

        return rawBody.takeIf { it.isNotBlank() } ?: fallbackMessage
    }

    suspend fun toRepoException(
        error: Throwable,
        fallbackMessage: String = "Request failed",
    ): Throwable {
        if (error is ApiErrorException) return error
        if (error is ResponseException) {
            val statusCode = error.response.status.value
            val rawBody = runCatching { error.response.bodyAsText() }.getOrDefault("")
            val parsedMessage = parseErrorBodyMessage(
                statusCode = statusCode,
                rawBody = rawBody,
                fallbackMessage = error.message ?: fallbackMessage,
            )
            return ApiErrorException(
                statusCode = statusCode,
                message = parsedMessage,
                cause = error,
            )
        }
        return error
    }

    suspend fun fromErrorResponse(
        response: HttpResponse,
        fallbackMessage: String = "Request failed",
    ): Exception {
        val statusCode = response.status.value
        val rawBody = runCatching { response.bodyAsText() }.getOrDefault("")
        val parsedMessage = parseErrorBodyMessage(
            statusCode = statusCode,
            rawBody = rawBody,
            fallbackMessage = fallbackMessage,
        )
        return ApiErrorException(statusCode = statusCode, message = parsedMessage)
    }

    fun isRetriableError(error: Throwable?): Boolean {
        if (error == null) return false
        if (error is ApiErrorException) {
            return error.statusCode == 401 ||
                error.statusCode == 408 ||
                error.statusCode in 500..599
        }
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
            val statusCode = when (error) {
                is ApiErrorException -> error.statusCode
                is ClientRequestException -> error.response.status.value
                else -> null
            }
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
