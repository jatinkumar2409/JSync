package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskForRoomDto
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository

class UpdateTaskForRoomUseCase(
    private val taskForRoomRepo: TaskForRoomRepository,
    private val taskForRoomDao: TaskForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular
) {
    suspend fun execute(taskForRoom: TaskForRoom): TaskForRoom {
        return try {
            val existing = taskForRoomDao.getTaskForRoomById(taskForRoom.id)
            val nextVersion = if (existing != null) existing.version + 1L else (if (taskForRoom.version > 0L) taskForRoom.version else 1L)
            val newState = if (existing?.syncState == SYNC_STATE.TO_BE_CREATED) SYNC_STATE.TO_BE_CREATED else SYNC_STATE.TO_BE_UPDATED

            val updatedRoomTask = taskForRoom.copy(
                version = nextVersion,
                syncState = newState,
                updatedAt = System.currentTimeMillis()
            )
            Log.i("UpdateTaskForRoomUC", "1. Updating TaskForRoom in SQLite Room DB: id=${updatedRoomTask.id}")
            taskForRoomDao.upsertTaskForRoom(updatedRoomTask)

            Log.d("UpdateTaskForRoomUC", "2. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()

            // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
            try {
                Log.d("UpdateTaskForRoomUC", "3. Attempting immediate HTTP update for room task id=${updatedRoomTask.id}")
                val dto = updatedRoomTask.toTaskForRoomDto()
                val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                    if (newState == SYNC_STATE.TO_BE_CREATED) {
                        taskForRoomRepo.addTaskForRoom(dto)
                    } else {
                        taskForRoomRepo.updateTaskForRoom(dto)
                    }
                }
                if (result.isSuccess) {
                    taskForRoomDao.markSyncedIfUnchanged(id = updatedRoomTask.id, expectedVersion = updatedRoomTask.version)
                    Log.d("UpdateTaskForRoomUC", "Immediate HTTP update succeeded; marked task id=${updatedRoomTask.id} as SYNCED")
                }
            } catch (e: Exception) {
                Log.w("UpdateTaskForRoomUC", "Immediate HTTP update failed (WorkManager will retry): ${e.message}")
            }

            updatedRoomTask
        } catch (e: Exception) {
            Log.e("UpdateTaskForRoomUC", "Error executing UpdateTaskForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
