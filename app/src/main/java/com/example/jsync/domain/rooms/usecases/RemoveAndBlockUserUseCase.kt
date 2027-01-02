package com.example.jsync.domain.rooms.usecases

import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.entities.TaskRoomMember
import com.example.jsync.domain.rooms.repos.RoomsRepository

class RemoveAndBlockUserUseCase(
    private val roomsRepository: RoomsRepository,
    private val taskRoomMemberDao: TaskRoomMemberDao
) {
    suspend fun execute(roomId: String, member: TaskRoomMember): Result<Boolean> {
        return roomsRepository.removeMemberAndBlockFromRoom(
            roomId = roomId,
            memberId = member.memberId
        ).onSuccess {
            taskRoomMemberDao.deleteMemberByIds(
                memberId = member.memberId,
                taskRoomId = roomId
            )
        }
    }
}
