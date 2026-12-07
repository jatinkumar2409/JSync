package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskForRoomAssigneeDto
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository

class RetryTaskAssigneeForRoomUseCase(
    private val repo: TaskForRoomRepository,
    private val dao: TaskAssigneeForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(assignee: TaskAssigneeForRoom) {
        val dto = assignee.toTaskForRoomAssigneeDto()
        val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
            if (assignee.syncState == SYNC_STATE.TO_BE_DELETED) {
                repo.removeTaskAssignment(
                    roomId = assignee.taskRoomId,
                    taskForRoomId = assignee.taskForRoomId,
                    assigneeId = assignee.assigneeId
                )
            } else {
                repo.assignUserToTask(dto)
            }
        }

        if (result.isSuccess) {
            if (assignee.syncState == SYNC_STATE.TO_BE_DELETED) {
                dao.deleteAssignee(assignee)
                Log.d("RetryAssigneeForRoomUC", "Deleted task assignee ${assignee.id} from local Room DB")
            } else {
                dao.markSyncedIfUnchanged(id = assignee.id, expectedVersion = assignee.version)
                Log.d("RetryAssigneeForRoomUC", "Marked task assignee ${assignee.id} as SYNCED in local Room DB")
            }
        } else {
            val error = result.exceptionOrNull() ?: Exception("Failed to sync room task assignee ${assignee.id}")
            Log.e("RetryAssigneeForRoomUC", "Retry failed for assignee ${assignee.id}: ${error.message}")
            throw error
        }
    }
}
