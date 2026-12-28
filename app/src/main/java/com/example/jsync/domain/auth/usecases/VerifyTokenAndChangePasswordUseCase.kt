package com.example.jsync.domain.auth.usecases

import android.util.Log
import com.example.jsync.data.models.EmailVerificationException
import com.example.jsync.data.models.VerificationSuccessResponse
import com.example.jsync.domain.auth.repos.EmailVerificationRepository

/**
 * Validates the password-reset token and new password, then submits the password reset request.
 */
class VerifyTokenAndChangePasswordUseCase(
    private val emailVerificationRepository: EmailVerificationRepository,
) {
    suspend fun execute(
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
        if (newPassword.length < MIN_PASSWORD_LENGTH) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Password must be at least $MIN_PASSWORD_LENGTH characters.",
                ),
            )
        }

        return try {
            emailVerificationRepository.verifyTokenAndResetPassword(
                token = normalizedToken,
                newPassword = newPassword,
            )
        } catch (e: Exception) {
            Log.e(TAG, "verifyTokenAndChangePassword failed: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "VerifyChangePassUC"
        private const val MIN_PASSWORD_LENGTH = 6
    }
}
