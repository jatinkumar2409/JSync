package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskForRoom
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository

class LoadTasksForRoomByDateServerUseCase(
    private val taskForRoomRepo: TaskForRoomRepository,
    private val taskForRoomDao: TaskForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(roomId: String, startOfDay: Long, endOfDay: Long, onError: (String) -> Unit = {}) {
        try {
            Log.d("LoadTasksForRoomByDateUC", "Loading tasks for room $roomId ($startOfDay - $endOfDay) from server with backoff...")
            val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                taskForRoomRepo.loadTasksForRoomByDate(roomId = roomId, startOfDay = startOfDay, endOfDay = endOfDay)
            }
            result.onSuccess { taskList ->
                Log.d("LoadTasksForRoomByDateUC", "Received ${taskList.size} room tasks from server")
                taskList.forEach { taskDto ->
                    if (taskDto.isDeleted) {
                        taskForRoomDao.deleteTaskForRoomById(taskDto.id)
                    } else {
                        val entity = taskDto.toTaskForRoom(syncState = SYNC_STATE.SYNCED)
                        taskForRoomDao.upsertTaskForRoom(entity)
                    }
                }
            }.onFailure { error ->
                Log.e("LoadTasksForRoomByDateUC", "Failed to load room tasks from server: ${error.message}", error)
                onError(error.message ?: "Failed to load room tasks from server")
            }
        } catch (e: Exception) {
            Log.e("LoadTasksForRoomByDateUC", "Error executing LoadTasksForRoomByDateServerUC: ${e.message}", e)
            onError(e.message ?: "Error loading room tasks from server")
        }
    }
}
