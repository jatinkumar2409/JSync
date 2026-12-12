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

class AddTaskForRoomUseCase(
    private val taskForRoomRepo: TaskForRoomRepository,
    private val taskForRoomDao: TaskForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular
) {
    suspend fun execute(taskForRoom: TaskForRoom): TaskForRoom {
        return try {
            val newRoomTask = taskForRoom.copy(
                version = if (taskForRoom.version > 0L) taskForRoom.version else 1L,
                syncState = SYNC_STATE.TO_BE_CREATED,
                updatedAt = System.currentTimeMillis()
            )
            Log.i("AddTaskForRoomUC", "1. Adding TaskForRoom to SQLite Room DB: id=${newRoomTask.id}")
            taskForRoomDao.upsertTaskForRoom(newRoomTask)

            Log.d("AddTaskForRoomUC", "2. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()

            // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
            try {
                Log.d("AddTaskForRoomUC", "3. Attempting immediate HTTP add for room task id=${newRoomTask.id}")
                val dto = newRoomTask.toTaskForRoomDto()
                val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                    taskForRoomRepo.addTaskForRoom(dto)
                }
                if (result.isSuccess) {
                    taskForRoomDao.markSyncedIfUnchanged(id = newRoomTask.id, expectedVersion = newRoomTask.version)
                    Log.d("AddTaskForRoomUC", "Immediate HTTP add succeeded; marked task id=${newRoomTask.id} as SYNCED")
                }
            } catch (e: Exception) {
                Log.w("AddTaskForRoomUC", "Immediate HTTP add failed (WorkManager will retry): ${e.message}")
            }

            newRoomTask
        } catch (e: Exception) {
            Log.e("AddTaskForRoomUC", "Error executing AddTaskForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
