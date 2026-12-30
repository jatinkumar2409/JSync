package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.nextLocalVersion
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.toTaskDto
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.domain.tasks.repos.TaskRepository
import kotlinx.coroutines.flow.first

class UpdateTaskUseCase(
    private val taskDao: TaskDao,
    private val syncSchedular: SyncSchedular,
    private val taskRepository: TaskRepository,
    private val prefDatastore: prefDatastore,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(task: TaskEntity): TaskEntity {
        val userId = prefDatastore.userId.first() ?: ""
        val existingTask = taskDao.getTaskById(task.id)

        val nextVersion = if (existingTask != null) {
            nextLocalVersion(existingTask.syncState, existingTask.version)
        } else {
            if (task.version > 0L) task.version else 1L
        }

        val newState = if (existingTask?.syncState == SYNC_STATE.TO_BE_CREATED) {
            SYNC_STATE.TO_BE_CREATED
        } else {
            SYNC_STATE.TO_BE_UPDATED
        }

        val newTask = task.copy(
            userId = userId,
            version = nextVersion,
            syncState = newState,
            updatedAt = System.currentTimeMillis()
        )
        Log.i("UpdateTaskUseCase", "1. Updating Task in Room DB: id=${newTask.id}, state=$newState, version=$nextVersion")
        taskDao.upsertTask(newTask)

        Log.d("UpdateTaskUseCase", "2. Enqueueing WorkManager sync for task ${newTask.id}")
        syncSchedular.enqueueSync()

        // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
        try {
            Log.d("UpdateTaskUseCase", "3. Attempting immediate HTTP update for task ${newTask.id}")
            val dto = newTask.toTaskDto()
            val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                if (newState == SYNC_STATE.TO_BE_CREATED) {
                    taskRepository.addTask(dto)
                } else {
                    taskRepository.updateTask(dto)
                }
            }
            if (result.isSuccess) {
                taskDao.markSyncedIfUnchanged(
                    id = newTask.id,
                    userId = newTask.userId,
                    expectedVersion = newTask.version
                )
                Log.d("UpdateTaskUseCase", "Immediate HTTP update succeeded; marked task ${newTask.id} as SYNCED")
            }
        } catch (e: Exception) {
            Log.w("UpdateTaskUseCase", "Immediate HTTP update failed (WorkManager will retry): ${e.message}")
        }

        return newTask
    }
}
