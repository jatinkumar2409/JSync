package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskForRoomDiscussionMessageDto
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomDiscussionMessageRepository

class AddTaskForRoomDiscussionMessageUseCase(
    private val repo: TaskForRoomDiscussionMessageRepository,
    private val dao: TaskForRoomDiscussionMessageDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular
) {
    suspend fun execute(message: TaskForRoomDiscussionMessage) {
        try {
            val newMsg = message.copy(
                version = if (message.version > 0L) message.version else 1L,
                syncState = SYNC_STATE.TO_BE_CREATED,
                hasRead = true
            )
            Log.i("AddDiscussionMsgUC", "1. Saving message to SQLite Room DB: id=${newMsg.id}")
            dao.upsertMessage(newMsg)

            Log.d("AddDiscussionMsgUC", "2. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()

            // 3. Immediately attempt HTTP request
            try {
                Log.d("AddDiscussionMsgUC", "3. Attempting immediate HTTP add for discussion message id=${newMsg.id}")
                val dto = newMsg.toTaskForRoomDiscussionMessageDto()
                val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                    repo.addTaskForRoomDiscussionMessage(dto)
                }
                if (result.isSuccess) {
                    dao.markSyncedIfUnchanged(id = newMsg.id, expectedVersion = newMsg.version)
                    Log.d("AddDiscussionMsgUC", "Immediate HTTP add succeeded; marked message id=${newMsg.id} as SYNCED")
                }
            } catch (e: Exception) {
                Log.w("AddDiscussionMsgUC", "Immediate HTTP add failed (WorkManager will retry): ${e.message}")
            }
        } catch (e: Exception) {
            Log.e("AddDiscussionMsgUC", "Error executing AddTaskForRoomDiscussionMessageUseCase: ${e.message}", e)
            throw e
        }
    }
}
