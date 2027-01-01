package com.example.jsync.domain.rooms.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toAddTaskRoomDto
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.data.room.entities.TaskRoomMember
import com.example.jsync.domain.rooms.repos.RoomsRepository

class AddRoomUseCase(
    private val taskRoomDao: TaskRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val roomsRepository: RoomsRepository,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(taskRoom: TaskRoom): Result<TaskRoom> {
        return try {
            // Step 1: First try to add the room on the server with exponential backoff
            Log.d("AddRoomUseCase", "Attempting to create room ${taskRoom.id} on backend with exponential backoff...")
            val response = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                roomsRepository.createRoom(taskRoom.toAddTaskRoomDto())
            }

            // Step 2: If server succeeds, add it locally into SQLite Room with status SYNCED
            if (response.isSuccess) {
                val syncedRoom = taskRoom.copy(syncState = SYNC_STATE.SYNCED)
                taskRoomDao.upsertTaskRoom(syncedRoom)

                // Step 3: Automatically add creator as an Admin Room Member
                if (taskRoom.creatorId.isNotBlank()) {
                    val creatorMember = TaskRoomMember(
                        memberId = taskRoom.creatorId,
                        taskRoomId = taskRoom.id,
                        isAdmin = true,
                        joinedAt = taskRoom.createdAt,
                        syncState = SYNC_STATE.SYNCED
                    )
                    taskRoomMemberDao.upsertMember(creatorMember)
                    Log.d("AddRoomUseCase", "Automatically added creator ${taskRoom.creatorId} as Admin member of room ${taskRoom.id}")
                }

                Log.d("AddRoomUseCase", "Successfully created room ${syncedRoom.id} on server and saved to SQLite DB with status SYNCED")
                Result.success(syncedRoom)
            } else {
                val error = response.exceptionOrNull() ?: Exception("Backend failed to create room")
                Log.w("AddRoomUseCase", "Backend failed to create room ${taskRoom.id}: ${error.message}")
                Result.failure(error)
            }
        } catch (e: Exception) {
            Log.e("AddRoomUseCase", "Error executing AddRoomUseCase: ${e.message}", e)
            Result.failure(e)
        }
    }
}
