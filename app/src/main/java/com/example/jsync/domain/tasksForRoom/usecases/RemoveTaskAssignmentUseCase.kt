package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.data.models.UnassignTaskMessage
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.first

class RemoveTaskAssignmentUseCase(
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val syncSchedular: SyncSchedular,
    private val webSocketsRepo: WebSocketsRepo
) {
    suspend fun execute(assignee: TaskAssigneeForRoom) {
        try {
            val existing = taskAssigneeForRoomDao.getAssigneeById(assignee.id)
            val currentVersion = existing?.version ?: assignee.version

            if (existing?.syncState == SYNC_STATE.TO_BE_CREATED) {
                taskAssigneeForRoomDao.deleteAssignee(assignee)
            } else {
                val deletedAssignee = assignee.copy(
                    version = currentVersion + 1L,
                    syncState = SYNC_STATE.TO_BE_DELETED
                )
                Log.i("RemoveTaskAssignmentUC", "1. Marking TaskAssigneeForRoom as TO_BE_DELETED in SQLite Room DB: id=${deletedAssignee.id}")
                taskAssigneeForRoomDao.upsertAssignee(deletedAssignee)

                if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                    try {
                        Log.d("RemoveTaskAssignmentUC", "2. Sending UnassignTaskMessage over WebSocket")
                        webSocketsRepo.sendTask(
                            UnassignTaskMessage(
                                taskRoomId = deletedAssignee.taskRoomId,
                                roomId = deletedAssignee.taskRoomId,
                                taskForRoomId = deletedAssignee.taskForRoomId,
                                assigneeId = deletedAssignee.assigneeId
                            )
                        )
                    } catch (e: Exception) {
                        Log.w("RemoveTaskAssignmentUC", "WebSocket send failed: ${e.message}")
                    }
                }

                Log.d("RemoveTaskAssignmentUC", "3. Enqueueing WorkManager sync for room tasks")
                syncSchedular.enqueueSyncForRooms()
            }
        } catch (e: Exception) {
            Log.e("RemoveTaskAssignmentUC", "Error executing RemoveTaskAssignmentUseCase: ${e.message}", e)
            throw e
        }
    }
}
