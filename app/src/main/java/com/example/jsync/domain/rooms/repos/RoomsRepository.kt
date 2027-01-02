package com.example.jsync.domain.rooms.repos

import com.example.jsync.data.models.AddTaskRoomDTO
import com.example.jsync.data.models.JoinRoomsResponseDTO
import com.example.jsync.data.models.JoinTaskRoomDTO
import com.example.jsync.data.models.TaskRoomDTO

interface RoomsRepository {
    suspend fun getJoinedRooms(): Result<List<TaskRoomDTO>>
    suspend fun createRoom(addTaskRoomDTO: AddTaskRoomDTO): Result<Boolean>
    suspend fun joinRoom(joinTaskRoomDTO: JoinTaskRoomDTO): Result<JoinRoomsResponseDTO>
    suspend fun changeRoomPassword(
        roomId: String,
        oldPassword: String,
        newPassword: String
    ): Result<Boolean>
    suspend fun verifyAndResetRoomPassword(
        roomId: String,
        token: String,
        password: String
    ): Result<Boolean>
    suspend fun saveRoomSettings(
        roomId: String,
        allowMembersToCreateTasks: Boolean,
        allowMembersToAssignTasks: Boolean
    ): Result<Boolean>
    suspend fun createGroupAdmin(roomId: String, memberId: String): Result<Boolean>
    suspend fun leaveGroup(roomId: String): Result<Boolean>
    suspend fun deleteGroup(roomId: String): Result<Boolean>
    suspend fun removeMemberFromRoom(roomId: String, memberId: String): Result<Boolean>
    suspend fun removeMemberAndBlockFromRoom(roomId: String, memberId: String): Result<Boolean>
    suspend fun removeAsAdmin(roomId: String, memberId: String): Result<Boolean>
}
