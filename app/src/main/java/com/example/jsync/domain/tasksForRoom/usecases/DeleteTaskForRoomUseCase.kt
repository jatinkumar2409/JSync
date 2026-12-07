package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.toTaskDto
import com.example.jsync.data.models.DeleteTaskForRoomMessage
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class DeleteTaskForRoomUseCase(
    private val taskForRoomDao: TaskForRoomDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo
) {
    suspend fun execute(taskForRoom: TaskForRoom) {
        try {
            val existing = taskForRoomDao.getTaskForRoomById(taskForRoom.id)
            val currentVersion = existing?.version ?: taskForRoom.version

            if (existing?.syncState == SYNC_STATE.TO_BE_CREATED) {
                taskForRoomDao.deleteTaskForRoom(taskForRoom)
            } else {
                val deletedRoomTask = taskForRoom.copy(
                    version = currentVersion + 1L,
                    syncState = SYNC_STATE.TO_BE_DELETED,
                    updatedAt = System.currentTimeMillis()
                )
                Log.i("DeleteTaskForRoomUC", "1. Marking TaskForRoom as TO_BE_DELETED in SQLite Room DB: id=${deletedRoomTask.id}")
                taskForRoomDao.upsertTaskForRoom(deletedRoomTask)

                if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                    try {
                        val dto = deletedRoomTask.toTaskDto()
                        Log.d("DeleteTaskForRoomUC", "2. Sending DeleteTaskForRoomMessage over WebSocket")
                        webSocketsRepo.sendTask(
                            DeleteTaskForRoomMessage(
                                taskRoomId = deletedRoomTask.taskRoomId,
                                task = dto
                            )
                        )
                    } catch (e: Exception) {
                        Log.w("DeleteTaskForRoomUC", "WebSocket send failed: ${e.message}")
                    }
                }

                Log.d("DeleteTaskForRoomUC", "3. Enqueueing WorkManager sync for room tasks")
                syncSchedular.enqueueSyncForRooms()
            }
        } catch (e: Exception) {
            Log.e("DeleteTaskForRoomUC", "Error executing DeleteTaskForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
