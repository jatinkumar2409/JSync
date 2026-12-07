package com.example.jsync.domain.rooms.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.data.models.JoinTaskRoomDTO
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.domain.rooms.repos.RoomsRepository

class JoinRoomUseCase(
    private val roomsRepository: RoomsRepository,
    private val taskRoomDao: TaskRoomDao,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(
        joinTaskRoomDTO: JoinTaskRoomDTO,
        taskRoom: TaskRoom? = null
    ): Result<TaskRoom?> {
        return try {
            // Step 1: First call the backend API to join the room with exponential backoff
            Log.d("JoinRoomUseCase", "Attempting to join room ${joinTaskRoomDTO.roomId} on backend with exponential backoff...")
            val response = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                roomsRepository.joinRoom(joinTaskRoomDTO)
            }

            // Step 2: If backend returns 200 (Result.success), add the task room locally
            if (response.isSuccess) {
                Log.d("JoinRoomUseCase", "Backend successfully joined room ${joinTaskRoomDTO.roomId}")
                val roomToSave = taskRoom?.copy(syncState = SYNC_STATE.SYNCED) ?: TaskRoom(
                    id = joinTaskRoomDTO.roomId,
                    creatorId = "",
                    title = "",
                    password = joinTaskRoomDTO.password,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    syncState = SYNC_STATE.SYNCED
                )
                taskRoomDao.upsertTaskRoom(roomToSave)
                Log.d("JoinRoomUseCase", "Saved TaskRoom ${roomToSave.id} locally in SQLite DB with status SYNCED")
                Result.success(roomToSave)
            } else {
                val error = response.exceptionOrNull() ?: Exception("Failed to join room on server")
                Log.w("JoinRoomUseCase", "Backend failed to join room: ${error.message}")
                Result.failure(error)
            }
        } catch (e: Exception) {
            Log.e("JoinRoomUseCase", "Error executing JoinRoomUseCase: ${e.message}", e)
            Result.failure(e)
        }
    }
}
