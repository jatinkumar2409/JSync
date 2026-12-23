package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository

/**
 * Dedicated UseCase for marking or unmarking a non-recurring [TaskForRoom] as completed.
 * Only requires the caller to be an active member of the room.
 */
class MarkTaskForRoomCompletionUseCase(
    private val taskForRoomRepo: TaskForRoomRepository,
    private val taskForRoomDao: TaskForRoomDao,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular,
    private val permissionGuard: RoomTaskPermissionGuard
) {
    suspend fun markAsCompleted(taskForRoom: TaskForRoom): TaskForRoom {
        return updateCompletion(taskForRoom = taskForRoom, isCompleted = true)
    }

    suspend fun unmarkAsCompleted(taskForRoom: TaskForRoom): TaskForRoom {
        return updateCompletion(taskForRoom = taskForRoom, isCompleted = false)
    }

    private suspend fun updateCompletion(
        taskForRoom: TaskForRoom,
        isCompleted: Boolean
    ): TaskForRoom {
        return try {
            permissionGuard.requireActiveRoomMember(taskForRoom.taskRoomId)
            persistAndSyncRoomTaskUpdate(
                taskForRoom = taskForRoom.copy(hasDone = isCompleted),
                taskForRoomRepo = taskForRoomRepo,
                taskForRoomDao = taskForRoomDao,
                taskAssigneeForRoomDao = taskAssigneeForRoomDao,
                tokenAuthenticator = tokenAuthenticator,
                syncSchedular = syncSchedular,
                logTag = "MarkTaskCompForRoomUC"
            )
        } catch (e: Exception) {
            Log.e(
                "MarkTaskCompForRoomUC",
                "Error updating room task completion (isCompleted=$isCompleted): ${e.message}",
                e
            )
            throw e
        }
    }
}
