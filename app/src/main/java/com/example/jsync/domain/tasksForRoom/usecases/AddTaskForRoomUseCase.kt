package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import androidx.room.withTransaction
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskForRoomAssigneeDto
import com.example.jsync.core.helpers.toTaskForRoomDto
import com.example.jsync.data.models.toCreateTaskForRoomDto
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.JSyncDatabase
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository

class AddTaskForRoomUseCase(
    private val taskForRoomRepo: TaskForRoomRepository,
    private val taskForRoomDao: TaskForRoomDao,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val database: JSyncDatabase,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular,
    private val permissionGuard: RoomTaskPermissionGuard
) {
    suspend fun execute(
        taskForRoom: TaskForRoom,
        assignees: List<TaskAssigneeForRoom> = emptyList()
    ): TaskForRoom {
        return try {
            permissionGuard.requireCanManageTasks(taskForRoom.taskRoomId, action = "add")
            if (assignees.isNotEmpty()) {
                permissionGuard.requireCanAssignTasks(
                    roomId = taskForRoom.taskRoomId,
                    targetAssigneeIds = assignees.map { it.assigneeId }
                )
            }

            val newRoomTask = taskForRoom.copy(
                version = if (taskForRoom.version > 0L) taskForRoom.version else 1L,
                syncState = SYNC_STATE.TO_BE_CREATED,
                updatedAt = System.currentTimeMillis(),
                hasRead = true
            )
            val newAssignees = assignees.map { assignee ->
                assignee.copy(
                    taskRoomId = newRoomTask.taskRoomId,
                    taskForRoomId = newRoomTask.id,
                    version = if (assignee.version > 0L) assignee.version else 1L,
                    syncState = SYNC_STATE.TO_BE_CREATED
                )
            }

            Log.i("AddTaskForRoomUC", "1. Adding TaskForRoom and ${newAssignees.size} assignees in Room transaction: id=${newRoomTask.id}")
            database.withTransaction {
                taskForRoomDao.upsertTaskForRoom(newRoomTask)
                newAssignees.forEach { assignee ->
                    taskAssigneeForRoomDao.upsertAssignee(assignee)
                }
            }

            Log.d("AddTaskForRoomUC", "2. Enqueueing WorkManager sync for room tasks")
            syncSchedular.enqueueSyncForRooms()

            // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
            try {
                Log.d("AddTaskForRoomUC", "3. Attempting immediate HTTP add for room task id=${newRoomTask.id}")
                val dto = newRoomTask.toTaskForRoomDto().toCreateTaskForRoomDto(
                    taskAssignees = newAssignees.map { it.toTaskForRoomAssigneeDto() }
                )
                val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                    taskForRoomRepo.addTaskForRoom(dto)
                }
                if (result.isSuccess) {
                    database.withTransaction {
                        taskForRoomDao.markSyncedIfUnchanged(id = newRoomTask.id, expectedVersion = newRoomTask.version)
                        newAssignees.forEach { assignee ->
                            taskAssigneeForRoomDao.markSyncedIfUnchanged(
                                taskRoomId = assignee.taskRoomId,
                                taskForRoomId = assignee.taskForRoomId,
                                assigneeId = assignee.assigneeId,
                                expectedVersion = assignee.version
                            )
                        }
                    }
                    Log.d("AddTaskForRoomUC", "Immediate HTTP add succeeded; marked task id=${newRoomTask.id} and assignees as SYNCED")
                }
            } catch (e: Exception) {
                Log.w("AddTaskForRoomUC", "Immediate HTTP add failed (WorkManager will retry): ${e.message}")
            }

            newRoomTask
        } catch (e: Exception) {
            Log.e("AddTaskForRoomUC", "Error executing AddTaskForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
