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

class DeleteTaskUseCase(
    private val taskDao: TaskDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo,
    private val prefDatastore: prefDatastore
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
            taskDao.upsertTask(updatedTask)
            prefDatastore.saveToBeDeletedTasks(task.id)

            if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                try {
                    webSocketsRepo.sendTask(
                        com.example.jsync.data.models.DeleteTaskMessage(task = updatedTask.toTaskDto())
                    )
                } catch (e: Exception) {
                    Log.w("DeleteTaskUseCase", "WebSocket deleteTask failed: ${e.message}")
                }
            }

            syncSchedular.enqueueSync()
        }
    }
}
