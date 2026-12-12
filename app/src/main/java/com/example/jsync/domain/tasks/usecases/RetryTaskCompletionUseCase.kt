package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.toTaskCompletionDto
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo

class RetryTaskCompletionUseCase(
    private val taskCompletionRepo: TaskCompletionRepo,
    private val taskCompletionDao: TaskCompletionDao,
    private val prefDatastore: prefDatastore
) {
    suspend fun execute(taskCompletion: TaskCompletion) {
        try {
            Log.d("RetryTaskCompletionUC", "Executing HTTP REST request for task completion: ${taskCompletion.taskId}")
            val dto = taskCompletion.toTaskCompletionDto()
            val result = if (taskCompletion.syncState == SYNC_STATE.TO_BE_DELETED) {
                taskCompletionRepo.deleteTaskCompletionToServer(taskCompletion.taskId)
            } else {
                taskCompletionRepo.addTaskCompletionToServer(dto)
            }

            if (result.isSuccess) {
                if (taskCompletion.syncState == SYNC_STATE.TO_BE_DELETED) {
                    taskCompletionDao.deleteTaskCompletion(taskCompletion)
                    prefDatastore.removeToBeDeletedTaskCompletions(taskCompletion.taskId)
                } else {
                    taskCompletionDao.markSyncedIfUnchanged(
                        taskId = taskCompletion.taskId,
                        expectedVersion = taskCompletion.version
                    )
                }
                Log.d("RetryTaskCompletionUC", "HTTP REST request succeeded for completion: ${taskCompletion.taskId}")
            } else {
                val rawError = result.exceptionOrNull()?.message ?: ""
                val handledStale = StaleHandler.handleStaleTaskCompletionError(rawError, taskCompletion.version, taskCompletionDao)
                if (handledStale) {
                    Log.i("RetryTaskCompletionUC", "Stale completion resolved quietly in Room DB for completion: ${taskCompletion.taskId}")
                } else {
                    Log.e("RetryTaskCompletionUC", "HTTP REST request failed for task completion ${taskCompletion.taskId}: $rawError")
                    throw Exception(rawError)
                }
            }
        } catch (e: Exception) {
            Log.e("RetryTaskCompletionUC", "Error during retryTaskCompletion: ${e.message}", e)
            throw e
        }
    }
}
