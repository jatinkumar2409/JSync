package com.example.jsync.domain.sync.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.models.UnifiedSyncDataDTO
import com.example.jsync.domain.sync.repos.SyncRepository

class SyncDataUseCase(
    private val syncRepository: SyncRepository,
    private val syncPersonalTasksUseCase: SyncPersonalTasksUseCase,
    private val syncRoomsUseCase: SyncRoomsUseCase,
    private val prefDatastore: prefDatastore,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(
        sinceSeq: Long,
        onError: (String) -> Unit = {}
    ): Result<UnifiedSyncDataDTO> {
        return try {
            Log.d("SyncDataUseCase", "Starting unified sync (/sync_data) with sinceSeq=$sinceSeq")

            val syncResult = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                syncRepository.syncData(sinceSeq)
            }

            syncResult.onSuccess { data ->
                syncPersonalTasksUseCase.applyPersonalData(data.personalData)
                syncRoomsUseCase.applyRoomData(data.roomData)

                if (data.maxSeq > sinceSeq) {
                    prefDatastore.saveSeq(data.maxSeq)
                    Log.d("SyncDataUseCase", "Updated unified DataStore seq to ${data.maxSeq}")
                }
            }.onFailure { error ->
                Log.e("SyncDataUseCase", "Failed to sync unified data: ${error.message}", error)
                onError(error.message ?: "Failed to sync data")
            }

            syncResult
        } catch (e: Exception) {
            Log.e("SyncDataUseCase", "Error executing SyncDataUseCase: ${e.message}", e)
            onError(e.message ?: "Error syncing data")
            Result.failure(e)
        }
    }
}
