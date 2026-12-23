package com.example.jsync.data.tasks.impls

import android.content.Context
import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.nextLocalVersion
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.helpers.toTaskEntity
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.domain.tasks.repos.MainRepository
import com.example.jsync.domain.tasks.repos.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class MainRepoImplementation(
    private val dao: TaskDao,
    private val context: Context,
    private val repo: TaskRepository,
    private val prefDatastore: prefDatastore,
    private val syncSchedular: SyncSchedular,
    private val tokenAuthenticator: TokenAuthenticator
) : MainRepository {

    override suspend fun addTask(task: TaskEntity): TaskEntity {
        try {
            val userId = prefDatastore.userId.first() ?: ""
            val newTask = task.copy(
                userId = userId,
                version = if (task.version > 0L) task.version else 1L,
                syncState = SYNC_STATE.TO_BE_CREATED,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(newTask)
            syncSchedular.enqueueSync()
            return newTask
        } catch (e: Exception) {
            Log.d("tag1", "exception in add task is ${e.message}")
            throw e
        }
    }

    override suspend fun loadTasksFromServer(toBeDeleted: Set<String>, onError: (String) -> Unit) {
        try {
            Log.d("tag1", "load tasks from server is calling")
            val tasks = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                repo.getTasks()
            }
            tasks.onSuccess { list ->
                Log.d("tag1", "task is ${list.joinToString(" , ")}")
                list.forEach { task ->
                    if (task.isDeleted) {
                        Log.d("tag1", "deleting task with ${task.taskName}")
                        if (task.id in toBeDeleted) prefDatastore.removeToBeDeletedTasks(task.id)
                        dao.deleteTask(task.toTaskEntity())
                    } else {
                        if (task.id !in toBeDeleted) {
                            val existing = dao.getTaskById(task.id)
                            if (existing == null || task.version >= existing.version) {
                                dao.upsertTask(task.toTaskEntity())
                                Log.d("tag1", "upserting the task version ${task.version}")
                            }
                        }
                    }
                }
            }.onFailure {
                Log.d("tag", "Error while loading tasks " + it.message.toString())
                onError(it.message.toString())
            }
        } catch (e: Exception) {
            onError(e.message.toString())
        }
    }

    override fun getDisplayableTasks(userId: String): Flow<List<TaskEntity>> {
        return dao.getDisplayableTasks(userId)
    }

    override suspend fun updateTask(task: TaskEntity): TaskEntity {
        val userId = prefDatastore.userId.first() ?: ""
        val existingTask = dao.getTaskById(task.id)

        val nextVersion = if (existingTask != null) {
            if (task.version < existingTask.version) {
                val err = "Stale task update rejected for ID ${task.id}. Current DB version is ${existingTask.version}, but incoming update has version ${task.version}."
                Log.e("MainRepo", err)
                throw IllegalStateException(err)
            }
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
        dao.upsertTask(newTask)
        syncSchedular.enqueueSync()
        return newTask
    }

    override suspend fun deleteTask(task: TaskEntity) {
        val userId = prefDatastore.userId.first() ?: ""
        val existingTask = dao.getTaskById(task.id)

        if (existingTask?.syncState == SYNC_STATE.TO_BE_CREATED) {
            dao.deleteTask(task)
        } else {
            val targetTask = existingTask ?: task
            val updatedTask = task.copy(
                userId = userId,
                version = nextLocalVersion(targetTask.syncState, targetTask.version),
                syncState = SYNC_STATE.TO_BE_DELETED,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(updatedTask)
            prefDatastore.saveToBeDeletedTasks(task.id)
            syncSchedular.enqueueSync()
        }
    }

    override suspend fun getAllTasks(): Flow<List<TaskEntity>> {
        return dao.getAllTasks()
    }

    override suspend fun upsertSyncedTask(task: TaskEntity) {
        try {
            val existing = dao.getTaskById(task.id)
            if (existing == null || task.version >= existing.version) {
                dao.upsertTask(
                    task = task.copy(
                        syncState = SYNC_STATE.SYNCED
                    )
                )
            }
        } catch (e: Exception) {
            Log.d("tag2", "exception in upserting is ${e.message}")
        }
    }

    override suspend fun deleteSyncedTask(task: TaskEntity) {
        dao.deleteTask(task)
    }

    override fun getTasksOfDate(belongsToDate: Long, userId: String): Flow<List<TaskEntity>> {
        return dao.getTasksByDate(
            userId = userId,
            startOfDay = timeHelper.getStartOfDay(belongsToDate),
            endOfDay = timeHelper.getEndOfDay(belongsToDate)
        )
    }

    override suspend fun getTaskCompletionsByDateFromRoom(
        date: Long,
        onError: (String) -> Unit
    ) {
    }
}
