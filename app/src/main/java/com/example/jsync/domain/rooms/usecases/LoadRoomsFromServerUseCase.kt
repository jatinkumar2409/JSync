package com.example.jsync.domain.rooms.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toTaskRoom
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.domain.rooms.repos.RoomsRepository

class LoadRoomsFromServerUseCase(
    private val roomsRepository: RoomsRepository,
    private val taskRoomDao: TaskRoomDao,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(onError: (String) -> Unit = {}) {
        try {
            Log.d("LoadRoomsFromServerUC", "Loading rooms from server with exponential backoff...")
            val result = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                roomsRepository.getJoinedRooms()
            }
            result.onSuccess { roomList ->
                Log.d("LoadRoomsFromServerUC", "Received ${roomList.size} rooms from server")
                roomList.forEach { roomDto ->
                    val entity = roomDto.toTaskRoom(syncState = SYNC_STATE.SYNCED)
                    taskRoomDao.upsertTaskRoom(entity)
                }
            }.onFailure { error ->
                Log.e("LoadRoomsFromServerUC", "Failed to load rooms from server: ${error.message}", error)
                onError(error.message ?: "Failed to load rooms from server")
            }
        } catch (e: Exception) {
            Log.e("LoadRoomsFromServerUC", "Error executing LoadRoomsFromServerUseCase: ${e.message}", e)
            onError(e.message ?: "Error loading rooms from server")
        }
    }
}
