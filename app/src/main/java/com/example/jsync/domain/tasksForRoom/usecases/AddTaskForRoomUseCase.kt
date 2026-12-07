package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.toTaskDto
import com.example.jsync.data.models.AddTaskForRoomMessage
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class AddTaskForRoomUseCase(
    private val taskForRoomDao: TaskForRoomDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo
) {
    suspend fun execute(taskForRoom: TaskForRoom): TaskForRoom {
        return try {
            val newRoomTask = taskForRoom.copy(
                version = if (taskForRoom.version > 0L) taskForRoom.version else 1L,
                syncState = SYNC_STATE.TO_BE_CREATED,
                updatedAt = System.currentTimeMillis()
            )
            Log.i("AddTaskForRoomUC", "1. Adding TaskForRoom to SQLite Room DB: id=${newRoomTask.id}")
            taskForRoomDao.upsertTaskForRoom(newRoomTask)

            if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                try {
                    val dto = newRoomTask.toTaskDto()
                    Log.d("AddTaskForRoomUC", "2. Sending AddTaskForRoomMessage over WebSocket")
                    webSocketsRepo.sendTask(
                        AddTaskForRoomMessage(
                            taskRoomId = newRoomTask.taskRoomId,
                            task = dto
                        )
                    )
                } catch (e: Exception) {
                    Log.w("AddTaskForRoomUC", "WebSocket send failed: ${e.message}")
                }
            }

            Log.d("AddTaskForRoomUC", "3. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()

            newRoomTask
        } catch (e: Exception) {
            Log.e("AddTaskForRoomUC", "Error executing AddTaskForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
