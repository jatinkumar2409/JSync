package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.nextLocalVersion
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.domain.tasksForRoom.repos.TaskCompletionForRoomRepository

class DeleteTaskCompletionForRoomUseCase(
    private val taskCompletionForRoomRepo: TaskCompletionForRoomRepository,
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular
) {
    suspend fun execute(completion: TaskCompletionForRoom) {
        try {
            val existing = taskCompletionForRoomDao.getTaskCompletionForRoomById(completion.taskForRoomId)

            if (existing?.syncState == SYNC_STATE.TO_BE_CREATED) {
                taskCompletionForRoomDao.deleteTaskCompletionForRoom(completion)
            } else {
                val targetCompletion = existing ?: completion
                val deletedCompletion = completion.copy(
                    version = nextLocalVersion(targetCompletion.syncState, targetCompletion.version),
                    syncState = SYNC_STATE.TO_BE_DELETED
                )
                Log.i("DeleteTaskCompForRoom", "1. Marking TaskCompletionForRoom as TO_BE_DELETED in SQLite Room DB: taskForRoomId=${deletedCompletion.taskForRoomId}")
                taskCompletionForRoomDao.upsertTaskCompletionForRoom(deletedCompletion)

                Log.d("DeleteTaskCompForRoom", "2. Enqueueing WorkManager sync for room tasks")
                syncSchedular.enqueueSyncForRooms()

                // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
                try {
                    Log.d("DeleteTaskCompForRoom", "3. Attempting immediate HTTP delete for room task completion taskForRoomId=${deletedCompletion.taskForRoomId}")
                    val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                        taskCompletionForRoomRepo.deleteTaskCompletionForRoom(
                            taskForRoomId = deletedCompletion.taskForRoomId,
                            version = deletedCompletion.version
                        )
                    }
                    if (result.isSuccess) {
                        taskCompletionForRoomDao.deleteTaskCompletionForRoom(deletedCompletion)
                        Log.d("DeleteTaskCompForRoom", "Immediate HTTP delete succeeded; removed completion taskForRoomId=${deletedCompletion.taskForRoomId} from local Room DB")
                    }
                } catch (e: Exception) {
                    Log.w("DeleteTaskCompForRoom", "Immediate HTTP delete failed (WorkManager will retry): ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("DeleteTaskCompForRoom", "Error executing DeleteTaskCompletionForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
