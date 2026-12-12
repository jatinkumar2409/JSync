package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskCompletionForRoom
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.domain.tasksForRoom.repos.TaskCompletionForRoomRepository

class LoadTaskCompletionsForRoomServerUseCase(
    private val taskCompletionForRoomRepo: TaskCompletionForRoomRepository,
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(roomId: String, startOfDay: Long, endOfDay: Long, onError: (String) -> Unit = {}) {
        try {
            Log.d("LoadTaskCompForRoomUC", "Loading completions for room $roomId ($startOfDay - $endOfDay) from server with backoff...")
            val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                taskCompletionForRoomRepo.loadTaskCompletionsForRoom(roomId = roomId, startOfDay = startOfDay, endOfDay = endOfDay)
            }
            result.onSuccess { completionList ->
                Log.d("LoadTaskCompForRoomUC", "Received ${completionList.size} room task completions from server")
                completionList.forEach { completionDto ->
                    if (completionDto.isDeleted) {
                        taskCompletionForRoomDao.deleteTaskCompletionForRoomById(completionDto.taskForRoomId)
                    } else {
                        val entity = completionDto.toTaskCompletionForRoom(syncState = SYNC_STATE.SYNCED)
                        taskCompletionForRoomDao.upsertTaskCompletionForRoom(entity)
                    }
                }
            }.onFailure { error ->
                Log.e("LoadTaskCompForRoomUC", "Failed to load room task completions from server: ${error.message}", error)
                onError(error.message ?: "Failed to load room task completions from server")
            }
        } catch (e: Exception) {
            Log.e("LoadTaskCompForRoomUC", "Error executing LoadTaskCompletionsForRoomServerUC: ${e.message}", e)
            onError(e.message ?: "Error loading room task completions from server")
        }
    }
}
