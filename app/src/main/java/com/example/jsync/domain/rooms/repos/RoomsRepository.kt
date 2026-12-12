package com.example.jsync.domain.rooms.repos

import com.example.jsync.data.models.AddTaskRoomDTO
import com.example.jsync.data.models.JoinRoomsResponseDTO
import com.example.jsync.data.models.JoinTaskRoomDTO
import com.example.jsync.data.models.TaskRoomDTO

interface RoomsRepository {
    suspend fun getJoinedRooms(): Result<List<TaskRoomDTO>>
    suspend fun createRoom(addTaskRoomDTO: AddTaskRoomDTO): Result<Boolean>
    suspend fun joinRoom(joinTaskRoomDTO: JoinTaskRoomDTO): Result<JoinRoomsResponseDTO>
}
