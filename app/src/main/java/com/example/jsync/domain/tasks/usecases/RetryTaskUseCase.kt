package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.toTaskCompletionDto
import com.example.jsync.core.helpers.toTaskDto
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo
import com.example.jsync.domain.tasks.repos.TaskRepository

class RetryTaskUseCase(
    private val taskRepository: TaskRepository,
    private val taskCompletionRepo: TaskCompletionRepo,
    private val taskDao: TaskDao,
    private val taskCompletionDao: TaskCompletionDao,
    private val prefDatastore: prefDatastore
) {
    suspend fun execute(task: TaskEntity, taskCompletion: TaskCompletion? = null) {
        try {
            Log.d("RetryTaskUseCase", "Executing HTTP REST request for task: ${task.id}, state: ${task.syncState}")

            if (task.syncState !in listOf(
                    SYNC_STATE.TO_ADD_TASK_COMPLETION,
                    SYNC_STATE.TO_DELETE_TASK_COMPLETION
                )
            ) {
                val taskDto = task.toTaskDto()
                val result = when (task.syncState) {
                    SYNC_STATE.TO_BE_CREATED -> taskRepository.addTask(taskDto)
                    SYNC_STATE.TO_BE_UPDATED -> taskRepository.updateTask(taskDto)
                    SYNC_STATE.TO_BE_DELETED -> taskRepository.deleteTask(task.id)
                    else -> Result.success(true)
                }

                if (result.isSuccess) {
                    if (task.syncState == SYNC_STATE.TO_BE_DELETED) {
                        taskDao.deleteTask(task)
                        prefDatastore.removeToBeDeletedTasks(task.id)
                    } else {
                        taskDao.markSyncedIfUnchanged(
                            id = task.id,
                            userId = task.userId,
                            expectedVersion = task.version
                        )
                    }
                    Log.d("RetryTaskUseCase", "HTTP REST request succeeded for task: ${task.id}")
                } else {
                    val rawError = result.exceptionOrNull()?.message ?: ""
                    val handledStale = StaleHandler.handleStaleTaskError(rawError, task.version, taskDao)
                    if (handledStale) {
                        Log.i("RetryTaskUseCase", "Stale task resolved quietly in Room DB for task: ${task.id}")
                    } else {
                        Log.e("RetryTaskUseCase", "HTTP REST request failed for task ${task.id}: $rawError")
                        throw Exception(rawError)
                    }
                }
            } else {
                if (taskCompletion == null) return
                Log.d("RetryTaskUseCase", "Executing HTTP REST request for task completion: ${taskCompletion.taskId}")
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
                    Log.d("RetryTaskUseCase", "HTTP REST request succeeded for completion: ${taskCompletion.taskId}")
                } else {
                    val rawError = result.exceptionOrNull()?.message ?: ""
                    val handledStale = StaleHandler.handleStaleTaskCompletionError(rawError, taskCompletion.version, taskCompletionDao)
                    if (handledStale) {
                        Log.i("RetryTaskUseCase", "Stale completion resolved quietly in Room DB for completion: ${taskCompletion.taskId}")
                    } else {
                        Log.e("RetryTaskUseCase", "HTTP REST request failed for completion ${taskCompletion.taskId}: $rawError")
                        throw Exception(rawError)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("RetryTaskUseCase", "Error during retryTask: ${e.message}", e)
            throw e
        }
    }
}
