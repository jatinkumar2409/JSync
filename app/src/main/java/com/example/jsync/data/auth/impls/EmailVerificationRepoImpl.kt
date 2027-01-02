package com.example.jsync.data.auth.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.data.models.AuthTokens
import com.example.jsync.data.models.EmailVerificationException
import com.example.jsync.data.models.SendVerificationRequest
import com.example.jsync.data.models.VerificationSuccessResponse
import com.example.jsync.data.models.VerificationTokenIntent
import com.example.jsync.data.models.VerifyTokenAndResetPasswordRequest
import com.example.jsync.data.models.VerifyTokenAndSignUpRequest
import com.example.jsync.domain.auth.repos.EmailVerificationRepository
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.utils.io.printStack

class EmailVerificationRepoImpl : EmailVerificationRepository {

    private val client = GetClient.getClient(
        connectionTimeout = 90_000L,
        requestTimeout = 70_000L,
        socketTimeout = 70_000L,
    )

    override suspend fun sendVerification(
        purpose: VerificationTokenIntent,
        email: String,
    ): Result<VerificationSuccessResponse> {
        val trimmedEmail = email.trim()
        if (!EMAIL_REGEX.matches(trimmedEmail)) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Please enter a valid email address.",
                ),
            )
        }

        val result = executePost<SendVerificationRequest, VerificationSuccessResponse>(
            path = "/send_verification",
            body = SendVerificationRequest(
                purpose = purpose,
                email = trimmedEmail,
            ),
            defaultServerError = "Unable to send verification code. Please try again later.",
            defaultClientError = "Invalid verification request.",
        )

        return result.fold(
            onSuccess = { response ->
                if (response.success) {
                    Result.success(response)
                } else {
                    Result.failure(
                        EmailVerificationException(
                            statusCode = HttpStatusCode.OK.value,
                            message = "Unable to send verification code. Please try again later.",
                        ),
                    )
                }
            },
            onFailure = {
                Log.e(TAG , it.message.toString())
                it.printStack()
                Result.failure(it)
                },
        )
    }

    override suspend fun verifyTokenAndSignUp(
        token: String,
        name: String,
        password: String,
        fcmToken: String?,
        deviceId: String,
    ): Result<AuthTokens> {
        val normalizedToken = token.trim()
        val trimmedName = name.trim()
        val normalizedDeviceId = deviceId.trim()
        if (normalizedToken.isEmpty()) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Please enter the verification token.",
                ),
            )
        }
        if (trimmedName.isEmpty()) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Please enter your name.",
                ),
            )
        }
        if (password.isBlank()) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Password cannot be empty.",
                ),
            )
        }

        if (normalizedDeviceId.isEmpty()) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Device ID cannot be empty.",
                ),
            )
        }

        return executePost(
            path = "/verify_token_and_sign_up",
            body = VerifyTokenAndSignUpRequest(
                token = normalizedToken,
                name = trimmedName,
                password = password,
                fcmToken = fcmToken?.takeIf { it.isNotBlank() },
                deviceId = normalizedDeviceId,
            ),
            defaultServerError = "Unable to complete sign up right now. Please try again later.",
            defaultClientError = "Invalid or expired verification token.",
        )
    }

    override suspend fun verifyTokenAndResetPassword(
        token: String,
        newPassword: String,
    ): Result<VerificationSuccessResponse> {
        val normalizedToken = token.trim()
        if (normalizedToken.isEmpty()) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Please enter the verification token.",
                ),
            )
        }
        if (newPassword.isBlank()) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Password cannot be empty.",
                ),
            )
        }

        val result = executePost<VerifyTokenAndResetPasswordRequest, VerificationSuccessResponse>(
            path = "/verify_token_and_reset_password",
            body = VerifyTokenAndResetPasswordRequest(
                token = normalizedToken,
                newPassword = newPassword,
            ),
            defaultServerError = "Unable to reset password right now. Please try again later.",
            defaultClientError = "Invalid or expired verification token.",
        )

        return result.fold(
            onSuccess = { response ->
                if (response.success) {
                    Result.success(response)
                } else {
                    Result.failure(
                        EmailVerificationException(
                            statusCode = HttpStatusCode.OK.value,
                            message = "Unable to reset password right now. Please try again later.",
                        ),
                    )
                }
            },
            onFailure = { Result.failure(it) },
        )
    }

    private suspend inline fun <reified Req : Any, reified Res : Any> executePost(
        path: String,
        body: Req,
        defaultServerError: String,
        defaultClientError: String,
    ): Result<Res> {
        return try {
            val response = client.post(path) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            if (response.status == HttpStatusCode.OK) {
                Result.success(response.body<Res>())
            } else {
                val errorMessage = parseErrorMessage(
                    statusCode = response.status.value,
                    rawBody = response.bodyAsText(),
                    defaultServerError = defaultServerError,
                    defaultClientError = defaultClientError,
                )
                Result.failure(
                    EmailVerificationException(
                        statusCode = response.status.value,
                        message = errorMessage,
                    ),
                )
            }
        } catch (e: ClientRequestException) {
            val statusCode = e.response.status.value
            val rawBody = runCatching { e.response.bodyAsText() }.getOrDefault("")
            val errorMessage = parseErrorMessage(
                statusCode = statusCode,
                rawBody = rawBody,
                defaultServerError = defaultServerError,
                defaultClientError = defaultClientError,
            )
            Log.w(TAG, "POST $path failed with HTTP $statusCode")
            Result.failure(EmailVerificationException(statusCode = statusCode, message = errorMessage, cause = e))
        } catch (e: ServerResponseException) {
            val statusCode = e.response.status.value
            val rawBody = runCatching { e.response.bodyAsText() }.getOrDefault("")
            val errorMessage = parseErrorMessage(
                statusCode = statusCode,
                rawBody = rawBody,
                defaultServerError = defaultServerError,
                defaultClientError = defaultClientError,
            )
            Log.e(TAG, "POST $path failed with HTTP $statusCode")
            Result.failure(EmailVerificationException(statusCode = statusCode, message = errorMessage, cause = e))
        } catch (e: Exception) {
            Log.e(TAG, "POST $path failed: ${e.javaClass.simpleName}")
            Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Network error. Please check your connection and try again.",
                    cause = e,
                ),
            )
        }
    }

    private fun parseErrorMessage(
        statusCode: Int,
        rawBody: String,
        defaultServerError: String,
        defaultClientError: String,
    ): String {
        val fallback = if (statusCode >= 500) defaultServerError else defaultClientError
        return com.example.jsync.core.helpers.RetryRequest.parseErrorBodyMessage(
            statusCode = statusCode,
            rawBody = rawBody,
            fallbackMessage = fallback,
        )
    }

    companion object {
        private const val TAG = "EmailVerificationRepo"
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
