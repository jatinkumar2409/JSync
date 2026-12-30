package com.example.jsync.domain.auth.usecases

import android.util.Log
import com.example.jsync.core.helpers.FirebaseHelper
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.JSyncDatabase
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LogOutUseCase(
    private val prefDatastore: prefDatastore,
    private val manageToken: manageToken,
    private val webSocketsRepo: WebSocketsRepo,
    private val jsyncDatabase: JSyncDatabase
) {
    suspend fun execute() {
        try {
            Log.d("LogOutUseCase", "Disconnecting WebSocket connection...")
            webSocketsRepo.disconnect()

            Log.d("LogOutUseCase", "Clearing user data from prefDatastore...")
            prefDatastore.clearUserId()

            Log.d("LogOutUseCase", "Clearing tokens from manageToken...")
            manageToken.clearToken()
            FirebaseHelper.clearUserId()

            Log.d("LogOutUseCase", "Clearing all Room Database tables...")
            withContext(Dispatchers.IO) {
                jsyncDatabase.clearAllTables()
            }

            Log.d("LogOutUseCase", "Logout completed successfully")
        } catch (e: Exception) {
            Log.e("LogOutUseCase", "Error during logout: ${e.message}", e)
            throw e
        }
    }
}
