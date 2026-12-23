package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskForRoomDto
import com.example.jsync.data.models.toCreateTaskForRoomDto
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.domain.tasks.usecases.StaleHandler
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository

class RetryTaskForRoomUseCase(
    private val taskForRoomRepo: TaskForRoomRepository,
    private val taskForRoomDao: TaskForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(taskForRoom: TaskForRoom) {
        val dto = taskForRoom.toTaskForRoomDto()
        val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
            when (taskForRoom.syncState) {
                SYNC_STATE.TO_BE_CREATED -> taskForRoomRepo.addTaskForRoom(dto.toCreateTaskForRoomDto())
                SYNC_STATE.TO_BE_UPDATED -> taskForRoomRepo.updateTaskForRoom(dto)
                SYNC_STATE.TO_BE_DELETED -> taskForRoomRepo.deleteTaskForRoom(
                    roomId = taskForRoom.taskRoomId,
                    taskForRoomId = taskForRoom.id,
                    version = taskForRoom.version
                )
                else -> Result.success(true)
            }
        }

        if (result.isSuccess) {
            if (taskForRoom.syncState == SYNC_STATE.TO_BE_DELETED) {
                taskForRoomDao.deleteTaskForRoom(taskForRoom)
                Log.d("RetryTaskForRoomUC", "Deleted task ${taskForRoom.id} from local Room DB")
            } else {
                taskForRoomDao.markSyncedIfUnchanged(id = taskForRoom.id, expectedVersion = taskForRoom.version)
                Log.d("RetryTaskForRoomUC", "Marked task ${taskForRoom.id} as SYNCED in local Room DB")
            }
        } else {
            val rawError = result.exceptionOrNull()?.message ?: ""
            val handledStale = StaleHandler.handleStaleTaskForRoomError(rawError, taskForRoom.version, taskForRoomDao)
            if (handledStale) {
                Log.i("RetryTaskForRoomUC", "Stale room task resolved quietly in Room DB for task: ${taskForRoom.id}")
            } else {
                Log.e("RetryTaskForRoomUC", "Retry failed for task ${taskForRoom.id}: $rawError")
                throw Exception(rawError)
            }
        }
    }
}
