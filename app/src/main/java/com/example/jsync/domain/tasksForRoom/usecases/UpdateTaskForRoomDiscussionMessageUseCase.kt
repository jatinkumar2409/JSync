package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.nextLocalVersion
import com.example.jsync.core.helpers.toTaskForRoomDiscussionMessageDto
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage
import com.example.jsync.domain.tasks.usecases.StaleHandler
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomDiscussionMessageRepository

class UpdateTaskForRoomDiscussionMessageUseCase(
    private val repo: TaskForRoomDiscussionMessageRepository,
    private val dao: TaskForRoomDiscussionMessageDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular
) {
    suspend fun execute(message: TaskForRoomDiscussionMessage) {
        try {
            val existing = dao.getMessageById(message.id)
            val nextVersion = if (existing != null) {
                nextLocalVersion(existing.syncState, existing.version)
            } else {
                if (message.version > 0L) message.version else 1L
            }
            val newState = if (existing?.syncState == SYNC_STATE.TO_BE_CREATED) SYNC_STATE.TO_BE_CREATED else SYNC_STATE.TO_BE_UPDATED

            val updatedMsg = message.copy(
                version = nextVersion,
                updatedAt = System.currentTimeMillis(),
                syncState = newState,
                hasRead = true
            )
            Log.i("UpdateDiscussionMsgUC", "1. Saving updated message to SQLite Room DB: id=${updatedMsg.id}")
            dao.upsertMessage(updatedMsg)

            Log.d("UpdateDiscussionMsgUC", "2. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()

            // 3. Immediately attempt HTTP request
            try {
                Log.d("UpdateDiscussionMsgUC", "3. Attempting immediate HTTP update for message id=${updatedMsg.id}")
                val dto = updatedMsg.toTaskForRoomDiscussionMessageDto()
                val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                    if (newState == SYNC_STATE.TO_BE_CREATED) {
                        repo.addTaskForRoomDiscussionMessage(dto)
                    } else {
                        repo.updateTaskForRoomDiscussionMessage(dto)
                    }
                }
                if (result.isSuccess) {
                    dao.markSyncedIfUnchanged(id = updatedMsg.id, expectedVersion = updatedMsg.version)
                    Log.d("UpdateDiscussionMsgUC", "Immediate HTTP update succeeded; marked message id=${updatedMsg.id} as SYNCED")
                }
            } catch (e: Exception) {
                val rawError = e.message ?: ""
                val handledStale = StaleHandler.handleStaleTaskDiscussionMessageError(rawError, updatedMsg.version, dao)
                if (handledStale) {
                    Log.i("UpdateDiscussionMsgUC", "Stale message resolved quietly in Room DB for message: ${updatedMsg.id}")
                } else {
                    Log.w("UpdateDiscussionMsgUC", "Immediate HTTP update failed (WorkManager will retry): ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("UpdateDiscussionMsgUC", "Error executing UpdateTaskForRoomDiscussionMessageUseCase: ${e.message}", e)
            throw e
        }
    }
}
