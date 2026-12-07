package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.toTaskForRoomAssigneeDto
import com.example.jsync.data.models.AssignTaskMessage
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class AssignUserToTaskUseCase(
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo
) {
    suspend fun execute(assignee: TaskAssigneeForRoom) {
        try {
            val newAssignee = assignee.copy(
                version = if (assignee.version > 0L) assignee.version else 1L,
                syncState = SYNC_STATE.TO_BE_CREATED
            )
            Log.i("AssignUserToTaskUC", "1. Saving TaskAssigneeForRoom to SQLite Room DB: id=${newAssignee.id}")
            taskAssigneeForRoomDao.upsertAssignee(newAssignee)

            if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                try {
                    val dto = newAssignee.toTaskForRoomAssigneeDto()
                    Log.d("AssignUserToTaskUC", "2. Sending AssignTaskMessage over WebSocket")
                    webSocketsRepo.sendTask(
                        AssignTaskMessage(
                            taskRoomId = newAssignee.taskRoomId,
                            assignment = dto
                        )
                    )
                } catch (e: Exception) {
                    Log.w("AssignUserToTaskUC", "WebSocket send failed: ${e.message}")
                }
            }

            Log.d("AssignUserToTaskUC", "3. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()
        } catch (e: Exception) {
            Log.e("AssignUserToTaskUC", "Error executing AssignUserToTaskUseCase: ${e.message}", e)
            throw e
        }
    }
}
