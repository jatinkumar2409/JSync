package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskCompletionDto
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo

class AddTaskCompletionUseCase(
    private val taskCompletionDao: TaskCompletionDao,
    private val syncSchedular: SyncSchedular,
    private val taskCompletionRepo: TaskCompletionRepo,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(taskCompletion: TaskCompletion) {
        try {
            val newCompletion = taskCompletion.copy(
                version = if (taskCompletion.version > 0L) taskCompletion.version else 1L
            )
            Log.i("AddTaskCompletionUC", "1. Adding TaskCompletion to Room DB: taskId=${newCompletion.taskId}")
            taskCompletionDao.upsertTaskCompletion(newCompletion)

            Log.d("AddTaskCompletionUC", "2. Enqueueing WorkManager sync for task completion ${newCompletion.taskId}")
            syncSchedular.enqueueSync()

            // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
            try {
                Log.d("AddTaskCompletionUC", "3. Attempting immediate HTTP add for task completion ${newCompletion.taskId}")
                val dto = newCompletion.toTaskCompletionDto()
                val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                    taskCompletionRepo.addTaskCompletionToServer(dto)
                }
                if (result.isSuccess) {
                    taskCompletionDao.markSyncedIfUnchanged(
                        taskId = newCompletion.taskId,
                        expectedVersion = newCompletion.version
                    )
                    Log.d("AddTaskCompletionUC", "Immediate HTTP add succeeded; marked completion ${newCompletion.taskId} as SYNCED")
                }
            } catch (e: Exception) {
                Log.w("AddTaskCompletionUC", "Immediate HTTP add failed (WorkManager will retry): ${e.message}")
            }
        } catch (e: Exception) {
            Log.e("AddTaskCompletionUC", "Error adding completion: ${e.message}", e)
            throw e
        }
    }
}
