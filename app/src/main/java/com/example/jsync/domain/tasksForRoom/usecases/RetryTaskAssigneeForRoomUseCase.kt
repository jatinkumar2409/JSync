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
        val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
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
                Log.d("RetryAssigneeForRoomUC", "Deleted task assignee ${assignee.assigneeId} from local Room DB")
            } else {
                dao.markSyncedIfUnchanged(
                    taskRoomId = assignee.taskRoomId,
                taskForRoomId = assignee.taskForRoomId,
                assigneeId = assignee.assigneeId,
                expectedVersion = assignee.version
                )
                Log.d("RetryAssigneeForRoomUC", "Marked task assignee ${assignee.assigneeId} as SYNCED in local Room DB")
            }
        } else {
            val error = result.exceptionOrNull() ?: Exception("Failed to sync room task assignee ${assignee.assigneeId}")
            Log.e("RetryAssigneeForRoomUC", "Retry failed for assignee ${assignee.assigneeId}: ${error.message}")
            throw error
        }
    }
}
