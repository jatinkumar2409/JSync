package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.nextLocalVersion
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo

class DeleteTaskCompletionUseCase(
    private val taskCompletionDao: TaskCompletionDao,
    private val syncSchedular: SyncSchedular,
    private val taskCompletionRepo: TaskCompletionRepo,
    private val prefDatastore: prefDatastore,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(taskCompletion: TaskCompletion) {
        try {
            val existingCompletion = taskCompletionDao.getTaskCompletionById(taskCompletion.taskId)

            if (existingCompletion?.syncState == SYNC_STATE.TO_BE_CREATED) {
                taskCompletionDao.deleteTaskCompletion(taskCompletion)
                prefDatastore.saveToBeDeletedTaskCompletions(taskCompletion.taskId)
                syncSchedular.enqueueSync()
            } else {
                val targetCompletion = existingCompletion ?: taskCompletion
                val toDelete = taskCompletion.copy(
                    version = nextLocalVersion(targetCompletion.syncState, targetCompletion.version),
                    syncState = SYNC_STATE.TO_BE_DELETED
                )
                Log.i("DeleteTaskCompletionUC", "1. Marking TaskCompletion as TO_BE_DELETED in Room DB: taskId=${toDelete.taskId}")
                taskCompletionDao.upsertTaskCompletion(toDelete)
                prefDatastore.saveToBeDeletedTaskCompletions(taskCompletion.taskId)

                Log.d("DeleteTaskCompletionUC", "2. Enqueueing WorkManager sync for task completion ${toDelete.taskId}")
                syncSchedular.enqueueSync()

                // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
                try {
                    Log.d("DeleteTaskCompletionUC", "3. Attempting immediate HTTP delete for task completion ${toDelete.taskId}")
                    val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                        taskCompletionRepo.deleteTaskCompletionToServer(toDelete.taskId)
                    }
                    if (result.isSuccess) {
                        taskCompletionDao.deleteTaskCompletion(toDelete)
                        prefDatastore.removeToBeDeletedTaskCompletions(toDelete.taskId)
                        Log.d("DeleteTaskCompletionUC", "Immediate HTTP delete succeeded; removed completion ${toDelete.taskId} from local Room DB")
                    }
                } catch (e: Exception) {
                    Log.w("DeleteTaskCompletionUC", "Immediate HTTP delete failed (WorkManager will retry): ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("DeleteTaskCompletionUC", "Error deleting completion: ${e.message}", e)
            throw e
        }
    }
}
