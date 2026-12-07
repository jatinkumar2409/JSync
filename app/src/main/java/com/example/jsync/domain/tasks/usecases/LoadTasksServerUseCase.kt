package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.toTaskEntity
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.domain.tasks.repos.TaskRepository
import kotlinx.coroutines.flow.first

class LoadTasksServerUseCase(
    private val taskRepository: TaskRepository,
    private val taskDao: TaskDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val prefDatastore: prefDatastore
) {
    suspend fun execute(onError: (String) -> Unit) {
        try {
            val toBeDeleted = prefDatastore.getToBeDeletedTasks().first()
            val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                taskRepository.getTasks()
            }
            result.onSuccess { list ->
                list.forEach { task ->
                    if (task.isDeleted) {
                        if (task.id in toBeDeleted) prefDatastore.removeToBeDeletedTasks(task.id)
                        taskDao.deleteTask(task.toTaskEntity())
                    } else {
                        if (task.id !in toBeDeleted) {
                            val existing = taskDao.getTaskById(task.id)
                            if (existing == null || task.version >= existing.version) {
                                taskDao.upsertTask(task.toTaskEntity())
                            }
                        }
                    }
                }
            }.onFailure { e ->
                Log.e("LoadTasksServerUC", "Failed to load tasks from server: ${e.message}")
                onError(e.message ?: "Failed to load tasks")
            }
        } catch (e: Exception) {
            Log.e("LoadTasksServerUC", "Error executing LoadTasksServerUC: ${e.message}", e)
            onError(e.message ?: "Error loading tasks")
        }
    }
}
