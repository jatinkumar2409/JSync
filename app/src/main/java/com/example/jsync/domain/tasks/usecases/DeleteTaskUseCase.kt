package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.nextLocalVersion
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.domain.tasks.repos.TaskRepository
import kotlinx.coroutines.flow.first

class DeleteTaskUseCase(
    private val taskDao: TaskDao,
    private val syncSchedular: SyncSchedular,
    private val taskRepository: TaskRepository,
    private val prefDatastore: prefDatastore,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(task: TaskEntity) {
        val userId = prefDatastore.userId.first() ?: ""
        val existingTask = taskDao.getTaskById(task.id)

        if (existingTask?.syncState == SYNC_STATE.TO_BE_CREATED) {
            taskDao.deleteTask(task)
        } else {
            val targetTask = existingTask ?: task
            val updatedTask = task.copy(
                userId = userId,
                version = nextLocalVersion(targetTask.syncState, targetTask.version),
                syncState = SYNC_STATE.TO_BE_DELETED,
                updatedAt = System.currentTimeMillis()
            )
            Log.i("DeleteTaskUseCase", "1. Marking Task as TO_BE_DELETED in Room DB: id=${updatedTask.id}")
            taskDao.upsertTask(updatedTask)
            prefDatastore.saveToBeDeletedTasks(task.id)

            Log.d("DeleteTaskUseCase", "2. Enqueueing WorkManager sync for task ${updatedTask.id}")
            syncSchedular.enqueueSync()

            // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
            try {
                Log.d("DeleteTaskUseCase", "3. Attempting immediate HTTP delete for task ${updatedTask.id}")
                val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                    taskRepository.deleteTask(updatedTask.id)
                }
                if (result.isSuccess) {
                    taskDao.deleteTask(updatedTask)
                    prefDatastore.removeToBeDeletedTasks(updatedTask.id)
                    Log.d("DeleteTaskUseCase", "Immediate HTTP delete succeeded; removed task ${updatedTask.id} from local Room DB")
                }
            } catch (e: Exception) {
                Log.w("DeleteTaskUseCase", "Immediate HTTP delete failed (WorkManager will retry): ${e.message}")
            }
        }
    }
}
