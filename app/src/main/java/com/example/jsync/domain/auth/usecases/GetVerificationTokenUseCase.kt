package com.example.jsync.domain.auth.usecases

import android.util.Log
import com.example.jsync.data.models.EmailVerificationException
import com.example.jsync.data.models.VerificationSuccessResponse
import com.example.jsync.data.models.VerificationTokenPurpose
import com.example.jsync.domain.auth.repos.EmailVerificationRepository

/**
 * Validates the target email and requests a verification token for the given [VerificationTokenPurpose].
 */
class GetVerificationTokenUseCase(
    private val emailVerificationRepository: EmailVerificationRepository,
) {
    suspend fun execute(
        email: String,
        purpose: VerificationTokenPurpose,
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

        return try {
            emailVerificationRepository.sendVerification(
                purpose = purpose,
                email = trimmedEmail,
            )
        } catch (e: Exception) {
            Log.e(TAG, "getVerificationToken failed: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "GetVerificationTokenUC"
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
