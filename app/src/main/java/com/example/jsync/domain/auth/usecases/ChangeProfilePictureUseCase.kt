package com.example.jsync.domain.auth.usecases

import android.util.Log
import com.example.jsync.core.helpers.BitmapHelper
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.domain.auth.repos.AuthRepository
import kotlinx.coroutines.flow.firstOrNull

class ChangeProfilePictureUseCase(
    private val authRepository: AuthRepository,
    private val roomUserDao: RoomUserDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val prefDatastore: prefDatastore
) {
    suspend fun execute(
        imageBytes: ByteArray,
        fileName: String,
        contentType: String
    ): Result<String> {
        if (!contentType.startsWith("image/", ignoreCase = true)) {
            return Result.failure(
                IllegalArgumentException("Invalid image content type: '$contentType'. Must start with 'image/'.")
            )
        }

        val userId = prefDatastore.userId.firstOrNull()
        if (userId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("User is not authenticated."))
        }

        val scaledImageBytes = BitmapHelper.validateAndScaleImage(
            imageBytes = imageBytes,
            contentType = contentType
        ).getOrElse { error ->
            Log.w("ChangeProfilePicUC", "Image validation/scaling failed: ${error.message}")
            return Result.failure(error)
        }

        return try {
            val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                authRepository.changeProfilePicture(
                    imageBytes = scaledImageBytes,
                    fileName = fileName,
                    contentType = contentType
                )
            }

            result.onSuccess { profileUrl ->
                roomUserDao.updateUserProfile(userId = userId, profileUrl = profileUrl)
                Log.d("ChangeProfilePicUC", "Updated profile picture in Room for user $userId")
            }.onFailure { error ->
                Log.e("ChangeProfilePicUC", "Failed to change profile picture: ${error.message}", error)
            }

            result
        } catch (e: Exception) {
            Log.e("ChangeProfilePicUC", "Error changing profile picture: ${e.message}", e)
            Result.failure(e)
        }
    }
}
