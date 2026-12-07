package com.example.jsync.core.helpers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.domain.tasks.usecases.RetryTaskCompletionUseCase
import com.example.jsync.domain.tasks.usecases.RetryTaskUseCase
import kotlinx.coroutines.flow.first

class SyncWorkerForTasks(
    context: Context,
    params: WorkerParameters,
    private val dao: TaskDao,
    private val taskCompletionDao: TaskCompletionDao,
    private val prefDatastore: prefDatastore,
    private val retryTaskUseCase: RetryTaskUseCase,
    private val retryTaskCompletionUseCase: RetryTaskCompletionUseCase
) : CoroutineWorker(appContext = context, params = params) {

    override suspend fun doWork(): Result {
        Log.d("WORKER", "---- SyncWorker START ----")

        val userId = prefDatastore.userId.first() ?: ""
        if (userId.trim().isEmpty()) {
            Log.e("WORKER", "UserId is EMPTY → failing work")
            return Result.failure()
        }

        return try {
            val pendingTasks = dao.getPendingTasks(userId = userId)
            val pendingTaskCompletions = taskCompletionDao.getPendingTaskCompletions()
            Log.d("WORKER", "Pending tasks count: ${pendingTasks.size}")

            var shouldRetry = false

            for (task in pendingTasks) {
                Log.d("WORKER", "Processing task via RetryTaskUseCase: id=${task.id}, state=${task.syncState}")
                try {
                    retryTaskUseCase.execute(task)
                } catch (e: Exception) {
                    Log.e("WORKER", "RetryTaskUseCase failed for task ${task.id}: ${e.message}", e)
                    shouldRetry = true
                }
            }

            for (taskCompletion in pendingTaskCompletions) {
                Log.d("WORKER", "Processing completion via RetryTaskCompletionUseCase: id=${taskCompletion.id}, state=${taskCompletion.syncState}")
                try {
                    retryTaskCompletionUseCase.execute(taskCompletion)
                } catch (e: Exception) {
                    Log.e("WORKER", "RetryTaskCompletionUseCase failed for completion ${taskCompletion.id}: ${e.message}", e)
                    shouldRetry = true
                }
            }

            val stillPendingTasks = dao.getPendingTasks(userId = userId)
            val stillPendingCompletions = taskCompletionDao.getPendingTaskCompletions()

            val finalResult = when {
                shouldRetry || stillPendingTasks.isNotEmpty() || stillPendingCompletions.isNotEmpty() -> {
                    Log.d("WORKER", "Final decision: RETRY (pending items remaining)")
                    Result.retry()
                }
                else -> {
                    Log.d("WORKER", "Final decision: SUCCESS")
                    Result.success()
                }
            }

            Log.d("WORKER", "---- SyncWorker END ----")
            finalResult

        } catch (e: Exception) {
            Log.e("WORKER", "Global SyncWorker Exception: ${e.message}", e)
            Result.retry()
        }
    }
}
