package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.toTaskCompletionDto
import com.example.jsync.data.models.WebsocketMessage
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class AddTaskCompletionUseCase(
    private val taskCompletionDao: TaskCompletionDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo
) {
    suspend fun execute(taskCompletion: TaskCompletion) {
        try {
            val newCompletion = taskCompletion.copy(
                version = if (taskCompletion.version > 0L) taskCompletion.version else 1L
            )
            taskCompletionDao.upsertTaskCompletion(newCompletion)

            if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                try {
                    webSocketsRepo.sendTask(
                        com.example.jsync.data.models.TaskCompletionMessage(
                            taskCompletion = newCompletion.toTaskCompletionDto()
                        )
                    )
                } catch (e: Exception) {
                    Log.w("AddTaskCompletionUC", "WebSocket send failed: ${e.message}")
                }
            }

            syncSchedular.enqueueSync()
        } catch (e: Exception) {
            Log.e("AddTaskCompletionUC", "Error adding completion: ${e.message}", e)
            throw e
        }
    }
}
