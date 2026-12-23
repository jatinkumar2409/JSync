package com.example.jsync.domain.tasksForRoom.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.nextLocalVersion
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository

class DeleteTaskForRoomUseCase(
    private val taskForRoomRepo: TaskForRoomRepository,
    private val taskForRoomDao: TaskForRoomDao,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular,
    private val permissionGuard: RoomTaskPermissionGuard
) {
    suspend fun execute(taskForRoom: TaskForRoom) {
        try {
            permissionGuard.requireCanManageTasks(taskForRoom.taskRoomId, action = "delete")

            val existing = taskForRoomDao.getTaskForRoomById(taskForRoom.id)

            if (existing?.syncState == SYNC_STATE.TO_BE_CREATED) {
                taskForRoomDao.deleteTaskForRoom(taskForRoom)
            } else {
                val targetTask = existing ?: taskForRoom
                val deletedRoomTask = taskForRoom.copy(
                    version = nextLocalVersion(targetTask.syncState, targetTask.version),
                    syncState = SYNC_STATE.TO_BE_DELETED,
                    updatedAt = System.currentTimeMillis()
                )
                Log.i("DeleteTaskForRoomUC", "1. Marking TaskForRoom as TO_BE_DELETED in SQLite Room DB: id=${deletedRoomTask.id}")
                taskForRoomDao.upsertTaskForRoom(deletedRoomTask)

                Log.d("DeleteTaskForRoomUC", "2. Enqueueing WorkManager sync for room tasks")
                syncSchedular.enqueueSyncForRooms()

                // 3. Immediately attempt HTTP request with exponential backoff (2 retries)
                try {
                    Log.d("DeleteTaskForRoomUC", "3. Attempting immediate HTTP delete for room task id=${deletedRoomTask.id} in room=${deletedRoomTask.taskRoomId}")
                    val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                        taskForRoomRepo.deleteTaskForRoom(
                            roomId = deletedRoomTask.taskRoomId,
                            taskForRoomId = deletedRoomTask.id,
                            version = deletedRoomTask.version
                        )
                    }
                    if (result.isSuccess) {
                        taskForRoomDao.deleteTaskForRoom(deletedRoomTask)
                        Log.d("DeleteTaskForRoomUC", "Immediate HTTP delete succeeded; removed task id=${deletedRoomTask.id} from local Room DB")
                    }
                } catch (e: Exception) {
                    Log.w("DeleteTaskForRoomUC", "Immediate HTTP delete failed (WorkManager will retry): ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("DeleteTaskForRoomUC", "Error executing DeleteTaskForRoomUseCase: ${e.message}", e)
            throw e
        }
    }
}
