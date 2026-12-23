package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskForRoomAssigneeDto
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository

class AssignUserToTaskUseCase(
    private val taskForRoomRepo: TaskForRoomRepository,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular,
    private val permissionGuard: RoomTaskPermissionGuard
) {
    suspend fun execute(assignee: TaskAssigneeForRoom) {
        try {
            permissionGuard.requireCanAssignTasks(
                roomId = assignee.taskRoomId,
                targetAssigneeIds = listOf(assignee.assigneeId)
            )
            val newAssignee = assignee.copy(
                version = if (assignee.version > 0L) assignee.version else 1L,
                syncState = SYNC_STATE.TO_BE_CREATED
            )
            Log.i("AssignUserToTaskUC", "1. Saving TaskAssigneeForRoom to SQLite Room DB: assigneeId=${newAssignee.assigneeId}")
            taskAssigneeForRoomDao.upsertAssignee(newAssignee)

            Log.d("AssignUserToTaskUC", "2. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()

            // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
            try {
                Log.d("AssignUserToTaskUC", "3. Attempting immediate HTTP assign for assignee=${newAssignee.assigneeId}")
                val dto = newAssignee.toTaskForRoomAssigneeDto()
                val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                    taskForRoomRepo.assignUserToTask(dto)
                }
                if (result.isSuccess) {
                    taskAssigneeForRoomDao.markSyncedIfUnchanged(
                        taskRoomId = newAssignee.taskRoomId,
                        taskForRoomId = newAssignee.taskForRoomId,
                        assigneeId = newAssignee.assigneeId,
                        expectedVersion = newAssignee.version
                    )
                    Log.d("AssignUserToTaskUC", "Immediate HTTP assign succeeded; marked assignee=${newAssignee.assigneeId} as SYNCED")
                }
            } catch (e: Exception) {
                Log.w("AssignUserToTaskUC", "Immediate HTTP assign failed (WorkManager will retry): ${e.message}")
            }
        } catch (e: Exception) {
            Log.e("AssignUserToTaskUC", "Error executing AssignUserToTaskUseCase: ${e.message}", e)
            throw e
        }
    }
}
