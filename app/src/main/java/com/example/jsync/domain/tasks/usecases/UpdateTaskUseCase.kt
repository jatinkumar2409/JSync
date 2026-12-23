package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.nextLocalVersion
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.toTaskDto
import com.example.jsync.data.models.WebsocketMessage
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class UpdateTaskUseCase(
    private val taskDao: TaskDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo,
    private val prefDatastore: prefDatastore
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
        taskDao.upsertTask(newTask)

        if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
            try {
                webSocketsRepo.sendTask(
                    com.example.jsync.data.models.UpdateTaskMessage(task = newTask.toTaskDto())
                )
            } catch (e: Exception) {
                Log.w("UpdateTaskUseCase", "WebSocket updateTask failed: ${e.message}")
            }
        }

        syncSchedular.enqueueSync()
        return newTask
    }
}
