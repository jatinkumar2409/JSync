package com.example.jsync.domain.auth.usecases

import android.content.Context
import android.util.Log
import com.example.jsync.core.helpers.DeviceIdHelper
import com.example.jsync.core.helpers.FirebaseHelper
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.models.AuthTokens
import com.example.jsync.data.models.EmailVerificationException
import com.example.jsync.data.models.VerificationSuccessResponse
import com.example.jsync.data.models.VerificationTokenPurpose
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.entities.RoomUser
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.domain.auth.repos.EmailVerificationRepository

class SendVerificationTokenAndCreateAccountUseCase(
    private val context: Context,
    private val emailVerificationRepository: EmailVerificationRepository,
    private val manageToken: manageToken,
    private val prefDatastore: prefDatastore,
    private val roomUserDao: RoomUserDao,
) {
    suspend fun sendVerificationToken(
        email: String,
        purpose: VerificationTokenPurpose = VerificationTokenPurpose.EMAIL_VERIFICATION,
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
        return emailVerificationRepository.sendVerification(
            purpose = purpose,
            email = trimmedEmail,
        )
    }

    suspend fun verifyTokenAndCreateAccount(
        token: String,
        name: String,
        email: String,
        password: String,
    ): Result<AuthTokens> {
        val normalizedToken = token.trim()
        val trimmedName = name.trim()
        val trimmedEmail = email.trim()

        if (normalizedToken.isEmpty()) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Please enter the verification token.",
                ),
            )
        }
        if (trimmedName.length < MIN_NAME_LENGTH) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Name must be at least $MIN_NAME_LENGTH characters.",
                ),
            )
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            return Result.failure(
                EmailVerificationException(
                    statusCode = null,
                    message = "Password must be at least $MIN_PASSWORD_LENGTH characters.",
                ),
            )
        }

        return try {
            val fcmToken = FirebaseHelper.loadFcmTokenSync()?.takeIf { it.isNotBlank() }
            val deviceId = DeviceIdHelper.getDeviceId(context)
            val result = emailVerificationRepository.verifyTokenAndSignUp(
                token = normalizedToken,
                name = trimmedName,
                password = password,
                fcmToken = fcmToken,
                deviceId = deviceId,
            )

            result.onSuccess { tokens ->
                manageToken.saveTokens(tokens.accessToken, tokens.refreshToken)
                prefDatastore.saveUserId(tokens.userId)
                FirebaseHelper.setUserId(tokens.userId)
                roomUserDao.upsertUser(
                    RoomUser(
                        userId = tokens.userId,
                        name = trimmedName,
                        email = trimmedEmail,
                        profile = null,
                        syncState = SYNC_STATE.SYNCED,
                    ),
                )
                Log.i(TAG, "Account verified and created for userId=${tokens.userId}")
            }

            result
        } catch (e: Exception) {
            Log.e(TAG, "verifyTokenAndCreateAccount failed: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "SendVerifyCreateUC"
        private const val MIN_NAME_LENGTH = 2
        private const val MIN_PASSWORD_LENGTH = 6
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
