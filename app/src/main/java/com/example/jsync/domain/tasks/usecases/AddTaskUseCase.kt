package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.helpers.toTaskDto
import com.example.jsync.data.models.WebsocketMessage
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class AddTaskUseCase(
    private val taskDao: TaskDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo,
    private val prefDatastore: prefDatastore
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
            Log.i("AddTaskUseCase", "Creating Task -> ID: ${newTask.id}, Name: '${newTask.taskName}', UserId: '$userId', BelongsToDate: ${newTask.belongsToDate} (${timeHelper.formatDate(newTask.belongsToDate)}), Version: ${newTask.version}")

            taskDao.upsertTask(newTask)
            Log.d("AddTaskUseCase", "Successfully saved Task ${newTask.id} to Room DB with state TO_BE_CREATED")

            val wsState = webSocketsRepo.websocketState.first()
            Log.d("AddTaskUseCase", "WebSocket state: $wsState")

            if (wsState == WebsocketState.CONNECTED) {
                try {
                    val dto = newTask.toTaskDto()
                    Log.d("AddTaskUseCase", "Sending WebSocket frame for task ${newTask.id}: $dto")
                    webSocketsRepo.sendTask(
                        com.example.jsync.data.models.TaskMessage(task = dto)
                    )
                    Log.i("AddTaskUseCase", "Successfully sent task ${newTask.id} over WebSocket")
                } catch (e: Exception) {
                    Log.w("AddTaskUseCase", "WebSocket sendTask failed for task ${newTask.id}: ${e.message}", e)
                }
            } else {
                Log.w("AddTaskUseCase", "WebSocket is NOT connected ($wsState) -> Skipping WebSocket send for task ${newTask.id}")
            }

            syncSchedular.enqueueSync()
            Log.d("AddTaskUseCase", "Enqueued WorkManager sync for task ${newTask.id}")

            return newTask
        } catch (e: Exception) {
            Log.e("AddTaskUseCase", "Error executing AddTaskUseCase for task '${task.taskName}': ${e.message}", e)
            throw e
        }
    }
}
