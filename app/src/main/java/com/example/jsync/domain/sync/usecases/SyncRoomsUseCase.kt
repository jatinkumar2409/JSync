package com.example.jsync.domain.sync.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.toTaskAssigneeForRoom
import com.example.jsync.core.helpers.toTaskCompletionForRoom
import com.example.jsync.core.helpers.toTaskForRoom
import com.example.jsync.core.helpers.toTaskRoom
import com.example.jsync.data.models.RoomSyncDataDTO
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.domain.sync.repos.SyncRepository
import kotlinx.coroutines.flow.first

class SyncRoomsUseCase(
    private val syncRepository: SyncRepository,
    private val taskRoomDao: TaskRoomDao,
    private val taskForRoomDao: TaskForRoomDao,
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val prefDatastore: prefDatastore,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(onError: (String) -> Unit = {}): Result<RoomSyncDataDTO> {
        return try {
            val sinceSeq = prefDatastore.seq.first()
            Log.d("SyncRoomsUseCase", "Starting syncRooms with sinceSeq=$sinceSeq")

            val syncResult = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                syncRepository.syncRooms(sinceSeq)
            }

            syncResult.onSuccess { data ->
                // Process Rooms
                data.rooms.forEach { remoteRoomDto ->
                    if (remoteRoomDto.isDeleted) {
                        taskRoomDao.deleteTaskRoomById(remoteRoomDto.id)
                    } else {
                        val localRoom = taskRoomDao.getTaskRoomById(remoteRoomDto.id)
                        if (localRoom == null || remoteRoomDto.version >= localRoom.version) {
                            taskRoomDao.upsertTaskRoom(remoteRoomDto.toTaskRoom(SYNC_STATE.SYNCED))
                        }
                    }
                }

                // Process Tasks for Rooms
                data.tasksForRoom.forEach { remoteTaskDto ->
                    if (remoteTaskDto.isDeleted) {
                        taskForRoomDao.deleteTaskForRoomById(remoteTaskDto.id)
                    } else {
                        val localTask = taskForRoomDao.getTaskForRoomById(remoteTaskDto.id)
                        if (localTask == null || remoteTaskDto.version >= localTask.version) {
                            taskForRoomDao.upsertTaskForRoom(remoteTaskDto.toTaskForRoom(SYNC_STATE.SYNCED))
                        }
                    }
                }

                // Process Task Completions for Rooms
                data.taskCompletionsForRoom.forEach { remoteCompletionDto ->
                    if (remoteCompletionDto.isDeleted) {
                        taskCompletionForRoomDao.deleteTaskCompletionForRoomById(remoteCompletionDto.id)
                    } else {
                        val localCompletion = taskCompletionForRoomDao.getTaskCompletionForRoomById(remoteCompletionDto.id)
                        if (localCompletion == null || remoteCompletionDto.version >= localCompletion.version) {
                            taskCompletionForRoomDao.upsertTaskCompletionForRoom(remoteCompletionDto.toTaskCompletionForRoom(SYNC_STATE.SYNCED))
                        }
                    }
                }

                // Process Task Assignments for Rooms
                data.taskAssignments.forEach { remoteAssigneeDto ->
                    val localAssignee = taskAssigneeForRoomDao.getAssigneeById(remoteAssigneeDto.id)
                    if (localAssignee == null || remoteAssigneeDto.version >= localAssignee.version) {
                        taskAssigneeForRoomDao.upsertAssignee(remoteAssigneeDto.toTaskAssigneeForRoom(SYNC_STATE.SYNCED))
                    }
                }

                // Update max sequence in DataStore
                if (data.maxSeq > sinceSeq) {
                    prefDatastore.saveSeq(data.maxSeq)
                    Log.d("SyncRoomsUseCase", "Updated DataStore seq to ${data.maxSeq}")
                }
            }.onFailure { error ->
                Log.e("SyncRoomsUseCase", "Failed to sync room data: ${error.message}", error)
                onError(error.message ?: "Failed to sync room data")
            }

            syncResult
        } catch (e: Exception) {
            Log.e("SyncRoomsUseCase", "Error executing SyncRoomsUseCase: ${e.message}", e)
            onError(e.message ?: "Error syncing room data")
            Result.failure(e)
        }
    }
}
