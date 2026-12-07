package com.example.jsync.domain.rooms.usecases

import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.entities.TaskRoom
import kotlinx.coroutines.flow.Flow

class LoadRoomsUseCase(
    private val taskRoomDao: TaskRoomDao
) {
    fun execute(): Flow<List<TaskRoom>> = taskRoomDao.getAllJoinedRooms()
}
