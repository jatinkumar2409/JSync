package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskForRoomDiscussionMessageDto
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage
import com.example.jsync.domain.tasks.usecases.StaleHandler
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomDiscussionMessageRepository

class RetryTaskDiscussionMessageForRoomUseCase(
    private val repo: TaskForRoomDiscussionMessageRepository,
    private val dao: TaskForRoomDiscussionMessageDao,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(message: TaskForRoomDiscussionMessage) {
        val dto = message.toTaskForRoomDiscussionMessageDto()
        val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
            when (message.syncState) {
                SYNC_STATE.TO_BE_CREATED -> repo.addTaskForRoomDiscussionMessage(dto)
                SYNC_STATE.TO_BE_UPDATED -> repo.updateTaskForRoomDiscussionMessage(dto)
                SYNC_STATE.TO_BE_DELETED -> repo.deleteTaskForRoomDiscussionMessage(message.id, message.version)
                else -> Result.success(true)
            }
        }

        if (result.isSuccess) {
            if (message.syncState == SYNC_STATE.TO_BE_DELETED) {
                dao.deleteMessage(message)
                Log.d("RetryDiscussionMsgUC", "Deleted message ${message.id} from local Room DB")
            } else {
                dao.markSyncedIfUnchanged(id = message.id, expectedVersion = message.version)
                Log.d("RetryDiscussionMsgUC", "Marked message ${message.id} as SYNCED in local Room DB")
            }
        } else {
            val rawError = result.exceptionOrNull()?.message ?: ""
            val handledStale = StaleHandler.handleStaleTaskDiscussionMessageError(rawError, message.version, dao)
            if (handledStale) {
                Log.i("RetryDiscussionMsgUC", "Stale message resolved quietly in Room DB for message: ${message.id}")
            } else {
                Log.e("RetryDiscussionMsgUC", "Retry failed for message ${message.id}: $rawError")
                throw Exception(rawError)
            }
        }
    }
}
