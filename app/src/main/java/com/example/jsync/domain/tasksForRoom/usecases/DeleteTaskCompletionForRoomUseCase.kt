package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.toTaskCompletionDto
import com.example.jsync.data.models.DeleteTaskCompletionForRoomMessage
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class DeleteTaskCompletionForRoomUseCase(
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo
) {
    suspend fun execute(completion: TaskCompletionForRoom) {
        try {
            val existing = taskCompletionForRoomDao.getTaskCompletionForRoomById(completion.id)
            val currentVersion = existing?.version ?: completion.version

            if (existing?.syncState == SYNC_STATE.TO_BE_CREATED) {
                taskCompletionForRoomDao.deleteTaskCompletionForRoom(completion)
            } else {
                val deletedCompletion = completion.copy(
                    version = currentVersion + 1L,
                    syncState = SYNC_STATE.TO_BE_DELETED
                )
                Log.i("DeleteTaskCompForRoom", "1. Marking TaskCompletionForRoom as TO_BE_DELETED in SQLite Room DB: id=${deletedCompletion.id}")
                taskCompletionForRoomDao.upsertTaskCompletionForRoom(deletedCompletion)

                if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                    try {
                        val dto = deletedCompletion.toTaskCompletionDto()
                        Log.d("DeleteTaskCompForRoom", "2. Sending DeleteTaskCompletionForRoomMessage over WebSocket")
                        webSocketsRepo.sendTask(
                            DeleteTaskCompletionForRoomMessage(
                                taskRoomId = deletedCompletion.taskRoomId,
                                taskCompletion = dto
                            )
                        )
                    } catch (e: Exception) {
                        Log.w("DeleteTaskCompForRoom", "WebSocket send failed: ${e.message}")
                    }
                }

                Log.d("DeleteTaskCompForRoom", "3. Enqueueing WorkManager sync for room tasks")
                syncSchedular.enqueueSyncForRooms()
            }
        } catch (e: Exception) {
            Log.e("DeleteTaskCompForRoom", "Error executing DeleteTaskCompletionForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
