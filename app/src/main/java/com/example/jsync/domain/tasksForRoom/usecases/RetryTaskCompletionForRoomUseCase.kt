package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskCompletionForRoomDto
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.domain.tasksForRoom.repos.TaskCompletionForRoomRepository

class RetryTaskCompletionForRoomUseCase(
    private val repo: TaskCompletionForRoomRepository,
    private val dao: TaskCompletionForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(completion: TaskCompletionForRoom) {
        val dto = completion.toTaskCompletionForRoomDto()
        val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
            if (completion.syncState == SYNC_STATE.TO_BE_DELETED) {
                repo.deleteTaskCompletionForRoom(
                    taskForRoomId = completion.taskForRoomId,
                    version = completion.version
                )
            } else {
                repo.addTaskCompletionForRoom(dto)
            }
        }

        if (result.isSuccess) {
            if (completion.syncState == SYNC_STATE.TO_BE_DELETED) {
                dao.deleteTaskCompletionForRoom(completion)
                Log.d("RetryTaskCompForRoomUC", "Deleted task completion for ${completion.taskForRoomId} from local Room DB")
            } else {
                dao.markSyncedIfUnchanged(taskForRoomId = completion.taskForRoomId, expectedVersion = completion.version)
                Log.d("RetryTaskCompForRoomUC", "Marked task completion for ${completion.taskForRoomId} as SYNCED in local Room DB")
            }
        } else {
            val error = result.exceptionOrNull() ?: Exception("Failed to sync room task completion ${completion.taskForRoomId}")
            Log.e("RetryTaskCompForRoomUC", "Retry failed for completion ${completion.taskForRoomId}: ${error.message}")
            throw error
        }
    }
}
