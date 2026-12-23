package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.nextLocalVersion
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage
import com.example.jsync.domain.tasks.usecases.StaleHandler
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomDiscussionMessageRepository

class DeleteTaskForRoomDiscussionMessageUseCase(
    private val repo: TaskForRoomDiscussionMessageRepository,
    private val dao: TaskForRoomDiscussionMessageDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular
) {
    suspend fun execute(message: TaskForRoomDiscussionMessage) {
        try {
            val existing = dao.getMessageById(message.id)

            if (existing?.syncState == SYNC_STATE.TO_BE_CREATED) {
                dao.deleteMessage(message)
            } else {
                val targetMessage = existing ?: message
                val deletedMsg = message.copy(
                    version = nextLocalVersion(targetMessage.syncState, targetMessage.version),
                    syncState = SYNC_STATE.TO_BE_DELETED,
                    updatedAt = System.currentTimeMillis()
                )
                Log.i("DeleteDiscussionMsgUC", "1. Marking message as TO_BE_DELETED in SQLite Room DB: id=${deletedMsg.id}")
                dao.upsertMessage(deletedMsg)

                Log.d("DeleteDiscussionMsgUC", "2. Enqueueing WorkManager sync for room tasks")
                syncSchedular.enqueueSyncForRooms()

                // 3. Immediately attempt HTTP request
                try {
                    Log.d("DeleteDiscussionMsgUC", "3. Attempting immediate HTTP delete for message id=${deletedMsg.id}")
                    val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                        repo.deleteTaskForRoomDiscussionMessage(deletedMsg.id, deletedMsg.version)
                    }
                    if (result.isSuccess) {
                        dao.deleteMessage(deletedMsg)
                        Log.d("DeleteDiscussionMsgUC", "Immediate HTTP delete succeeded; removed message id=${deletedMsg.id} from local Room DB")
                    }
                } catch (e: Exception) {
                    val rawError = e.message ?: ""
                    val handledStale = StaleHandler.handleStaleTaskDiscussionMessageError(rawError, deletedMsg.version, dao)
                    if (handledStale) {
                        Log.i("DeleteDiscussionMsgUC", "Stale message resolved quietly in Room DB for message: ${deletedMsg.id}")
                    } else {
                        Log.w("DeleteDiscussionMsgUC", "Immediate HTTP delete failed (WorkManager will retry): ${e.message}")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("DeleteDiscussionMsgUC", "Error executing DeleteTaskForRoomDiscussionMessageUseCase: ${e.message}", e)
            throw e
        }
    }
}
