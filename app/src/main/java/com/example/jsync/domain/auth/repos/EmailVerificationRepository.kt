package com.example.jsync.domain.auth.repos

import com.example.jsync.data.models.AuthTokens
import com.example.jsync.data.models.VerificationSuccessResponse
import com.example.jsync.data.models.VerificationTokenPurpose

interface EmailVerificationRepository {
    suspend fun sendVerification(
        purpose: VerificationTokenPurpose,
        email: String,
    ): Result<VerificationSuccessResponse>

    suspend fun verifyTokenAndSignUp(
        token: String,
        name: String,
        password: String,
        fcmToken: String? = null,
        deviceId: String,
    ): Result<AuthTokens>

    suspend fun verifyTokenAndResetPassword(
        token: String,
        newPassword: String,
    ): Result<VerificationSuccessResponse>
}
