package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.toTaskDto
import com.example.jsync.data.models.UpdateTaskForRoomMessage
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class UpdateTaskForRoomUseCase(
    private val taskForRoomDao: TaskForRoomDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo
) {
    suspend fun execute(taskForRoom: TaskForRoom): TaskForRoom {
        return try {
            val existing = taskForRoomDao.getTaskForRoomById(taskForRoom.id)
            val nextVersion = if (existing != null) existing.version + 1L else (if (taskForRoom.version > 0L) taskForRoom.version else 1L)
            val newState = if (existing?.syncState == SYNC_STATE.TO_BE_CREATED) SYNC_STATE.TO_BE_CREATED else SYNC_STATE.TO_BE_UPDATED

            val updatedRoomTask = taskForRoom.copy(
                version = nextVersion,
                syncState = newState,
                updatedAt = System.currentTimeMillis()
            )
            Log.i("UpdateTaskForRoomUC", "1. Updating TaskForRoom in SQLite Room DB: id=${updatedRoomTask.id}")
            taskForRoomDao.upsertTaskForRoom(updatedRoomTask)

            if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                try {
                    val dto = updatedRoomTask.toTaskDto()
                    Log.d("UpdateTaskForRoomUC", "2. Sending UpdateTaskForRoomMessage over WebSocket")
                    webSocketsRepo.sendTask(
                        UpdateTaskForRoomMessage(
                            taskRoomId = updatedRoomTask.taskRoomId,
                            task = dto
                        )
                    )
                } catch (e: Exception) {
                    Log.w("UpdateTaskForRoomUC", "WebSocket send failed: ${e.message}")
                }
            }

            Log.d("UpdateTaskForRoomUC", "3. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()

            updatedRoomTask
        } catch (e: Exception) {
            Log.e("UpdateTaskForRoomUC", "Error executing UpdateTaskForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
