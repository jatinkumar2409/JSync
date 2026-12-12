package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository

class RemoveTaskAssignmentUseCase(
    private val taskForRoomRepo: TaskForRoomRepository,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular
) {
    suspend fun execute(assignee: TaskAssigneeForRoom) {
        try {
            val existing = taskAssigneeForRoomDao.getAssignee(assignee.taskRoomId, assignee.taskForRoomId, assignee.assigneeId)
            val currentVersion = existing?.version ?: assignee.version

            if (existing?.syncState == SYNC_STATE.TO_BE_CREATED) {
                taskAssigneeForRoomDao.deleteAssignee(assignee)
            } else {
                val deletedAssignee = assignee.copy(
                    version = currentVersion + 1L,
                    syncState = SYNC_STATE.TO_BE_DELETED
                )
                Log.i("RemoveTaskAssignmentUC", "1. Marking TaskAssigneeForRoom as TO_BE_DELETED in SQLite Room DB: assigneeId=${deletedAssignee.assigneeId}")
                taskAssigneeForRoomDao.upsertAssignee(deletedAssignee)

                Log.d("RemoveTaskAssignmentUC", "2. Enqueueing WorkManager sync for room tasks")
                syncSchedular.enqueueSyncForRooms()

                // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
                try {
                    Log.d("RemoveTaskAssignmentUC", "3. Attempting immediate HTTP remove assignment for assignee=${deletedAssignee.assigneeId}")
                    val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                        taskForRoomRepo.removeTaskAssignment(
                            roomId = deletedAssignee.taskRoomId,
                            taskForRoomId = deletedAssignee.taskForRoomId,
                            assigneeId = deletedAssignee.assigneeId
                        )
                    }
                    if (result.isSuccess) {
                        taskAssigneeForRoomDao.deleteAssignee(deletedAssignee)
                        Log.d("RemoveTaskAssignmentUC", "Immediate HTTP remove assignment succeeded")
                    }
                } catch (e: Exception) {
                    Log.w("RemoveTaskAssignmentUC", "Immediate HTTP remove assignment failed (WorkManager will retry): ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("RemoveTaskAssignmentUC", "Error executing RemoveTaskAssignmentUseCase: ${e.message}", e)
            throw e
        }
    }
}
