package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.nextLocalVersion
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.toTaskCompletionDto
import com.example.jsync.data.models.WebsocketMessage
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class DeleteTaskCompletionUseCase(
    private val taskCompletionDao: TaskCompletionDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo,
    private val prefDatastore: prefDatastore
) {
    suspend fun execute(taskCompletion: TaskCompletion) {
        try {
            val existingCompletion = taskCompletionDao.getTaskCompletionById(taskCompletion.taskId)

            val updatedCompletion = if (existingCompletion?.syncState == SYNC_STATE.TO_BE_CREATED) {
                taskCompletionDao.deleteTaskCompletion(taskCompletion)
                taskCompletion
            } else {
                val targetCompletion = existingCompletion ?: taskCompletion
                val toDelete = taskCompletion.copy(
                    version = nextLocalVersion(targetCompletion.syncState, targetCompletion.version),
                    syncState = SYNC_STATE.TO_BE_DELETED
                )
                taskCompletionDao.upsertTaskCompletion(toDelete)
                toDelete
            }
            prefDatastore.saveToBeDeletedTaskCompletions(taskCompletion.taskId)

            if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                try {
                    webSocketsRepo.sendTask(
                        com.example.jsync.data.models.DeleteTaskCompletionMessage(
                            taskCompletion = updatedCompletion.toTaskCompletionDto()
                        )
                    )
                } catch (e: Exception) {
                    Log.w("DeleteTaskCompletionUC", "WebSocket send failed: ${e.message}")
                }
            }

            syncSchedular.enqueueSync()
        } catch (e: Exception) {
            Log.e("DeleteTaskCompletionUC", "Error deleting completion: ${e.message}", e)
            throw e
        }
    }
}
