package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.toTaskCompletionDto
import com.example.jsync.data.models.AddTaskCompletionForRoomMessage
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class AddTaskCompletionForRoomUseCase(
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo
) {
    suspend fun execute(completion: TaskCompletionForRoom) {
        try {
            val newCompletion = completion.copy(
                version = if (completion.version > 0L) completion.version else 1L,
                syncState = SYNC_STATE.TO_BE_CREATED
            )
            Log.i("AddTaskCompForRoomUC", "1. Adding TaskCompletionForRoom to SQLite Room DB: id=${newCompletion.id}")
            taskCompletionForRoomDao.upsertTaskCompletionForRoom(newCompletion)

            if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                try {
                    val dto = newCompletion.toTaskCompletionDto()
                    Log.d("AddTaskCompForRoomUC", "2. Sending AddTaskCompletionForRoomMessage over WebSocket")
                    webSocketsRepo.sendTask(
                        AddTaskCompletionForRoomMessage(
                            taskRoomId = newCompletion.taskRoomId,
                            taskCompletion = dto
                        )
                    )
                } catch (e: Exception) {
                    Log.w("AddTaskCompForRoomUC", "WebSocket send failed: ${e.message}")
                }
            }

            Log.d("AddTaskCompForRoomUC", "3. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()
        } catch (e: Exception) {
            Log.e("AddTaskCompForRoomUC", "Error executing AddTaskCompletionForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
