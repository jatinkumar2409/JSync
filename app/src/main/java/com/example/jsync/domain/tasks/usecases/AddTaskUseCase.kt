package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.helpers.toTaskDto
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.domain.tasks.repos.TaskRepository
import kotlinx.coroutines.flow.first

class AddTaskUseCase(
    private val taskDao: TaskDao,
    private val syncSchedular: SyncSchedular,
    private val taskRepository: TaskRepository,
    private val prefDatastore: prefDatastore,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(task: TaskEntity): TaskEntity {
        try {
            val userId = prefDatastore.userId.first() ?: ""
            val newTask = task.copy(
                userId = userId,
                version = if (task.version > 0L) task.version else 1L,
                syncState = SYNC_STATE.TO_BE_CREATED,
                updatedAt = System.currentTimeMillis()
            )
            Log.i("AddTaskUseCase", "1. Creating Task -> ID: ${newTask.id}, Name: '${newTask.taskName}', UserId: '$userId', BelongsToDate: ${newTask.belongsToDate} (${timeHelper.formatDate(newTask.belongsToDate)}), Version: ${newTask.version}")

            taskDao.upsertTask(newTask)
            Log.d("AddTaskUseCase", "Successfully saved Task ${newTask.id} to Room DB with state TO_BE_CREATED")

            Log.d("AddTaskUseCase", "2. Enqueueing WorkManager sync for task ${newTask.id}")
            syncSchedular.enqueueSync()

            // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
            try {
                Log.d("AddTaskUseCase", "3. Attempting immediate HTTP add for task ${newTask.id}")
                val dto = newTask.toTaskDto()
                val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                    taskRepository.addTask(dto)
                }
                if (result.isSuccess) {
                    taskDao.markSyncedIfUnchanged(
                        id = newTask.id,
                        userId = newTask.userId,
                        expectedVersion = newTask.version
                    )
                    Log.i("AddTaskUseCase", "Immediate HTTP add succeeded; marked task ${newTask.id} as SYNCED")
                }
            } catch (e: Exception) {
                Log.w("AddTaskUseCase", "Immediate HTTP add failed (WorkManager will retry): ${e.message}", e)
            }

            return newTask
        } catch (e: Exception) {
            Log.e("AddTaskUseCase", "Error executing AddTaskUseCase for task '${task.taskName}': ${e.message}", e)
            throw e
        }
    }
}
