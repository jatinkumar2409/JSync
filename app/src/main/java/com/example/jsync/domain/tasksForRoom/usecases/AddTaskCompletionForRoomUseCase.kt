package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskCompletionForRoomDto
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.domain.tasksForRoom.repos.TaskCompletionForRoomRepository

class AddTaskCompletionForRoomUseCase(
    private val taskCompletionForRoomRepo: TaskCompletionForRoomRepository,
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular
) {
    suspend fun execute(completion: TaskCompletionForRoom) {
        try {
            val newCompletion = completion.copy(
                version = if (completion.version > 0L) completion.version else 1L,
                syncState = SYNC_STATE.TO_BE_CREATED
            )
            Log.i("AddTaskCompForRoomUC", "1. Adding TaskCompletionForRoom to SQLite Room DB: taskForRoomId=${newCompletion.taskForRoomId}")
            taskCompletionForRoomDao.upsertTaskCompletionForRoom(newCompletion)

            Log.d("AddTaskCompForRoomUC", "2. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()

            // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
            try {
                Log.d("AddTaskCompForRoomUC", "3. Attempting immediate HTTP add for room task completion taskForRoomId=${newCompletion.taskForRoomId}")
                val dto = newCompletion.toTaskCompletionForRoomDto()
                val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                    taskCompletionForRoomRepo.addTaskCompletionForRoom(dto)
                }
                if (result.isSuccess) {
                    taskCompletionForRoomDao.markSyncedIfUnchanged(
                        taskForRoomId = newCompletion.taskForRoomId,
                        expectedVersion = newCompletion.version
                    )
                    Log.d("AddTaskCompForRoomUC", "Immediate HTTP add succeeded; marked completion taskForRoomId=${newCompletion.taskForRoomId} as SYNCED")
                }
            } catch (e: Exception) {
                Log.w("AddTaskCompForRoomUC", "Immediate HTTP add failed (WorkManager will retry): ${e.message}")
            }
        } catch (e: Exception) {
            Log.e("AddTaskCompForRoomUC", "Error executing AddTaskCompletionForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
