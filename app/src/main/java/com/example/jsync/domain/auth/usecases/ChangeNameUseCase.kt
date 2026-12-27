package com.example.jsync.domain.auth.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.domain.auth.repos.AuthRepository
import kotlinx.coroutines.flow.firstOrNull

class ChangeNameUseCase(
    private val authRepository: AuthRepository,
    private val roomUserDao: RoomUserDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val prefDatastore: prefDatastore
) {
    suspend fun execute(newName: String): Result<Boolean> {
        val trimmedName = newName.trim()
        if (trimmedName.length < 2) {
            return Result.failure(IllegalArgumentException("Name cannot be empty."))
        }

        val userId = prefDatastore.userId.firstOrNull()
        if (userId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("User is not authenticated."))
        }

        return try {
            val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                authRepository.changeName(trimmedName)
            }

            result.fold(
                onSuccess = { success ->
                    if (success) {
                        roomUserDao.updateUserName(userId = userId, name = trimmedName)
                        Log.d("ChangeNameUC", "Updated name in Room for user $userId")
                        Result.success(true)
                    } else {
                        Result.failure(Exception("Server returned success=false when changing name."))
                    }
                },
                onFailure = { error ->
                    Log.e("ChangeNameUC", "Failed to change name: ${error.message}", error)
                    Result.failure(error)
                }
            )
        } catch (e: Exception) {
            Log.e("ChangeNameUC", "Error changing name: ${e.message}", e)
            Result.failure(e)
        }
    }
}
