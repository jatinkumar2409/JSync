package com.example.jsync.domain.rooms.usecases

import com.example.jsync.domain.rooms.repos.RoomsRepository

class ChangeRoomPasswordUseCase(
    private val roomsRepository: RoomsRepository
) {
    suspend fun execute(
        roomId: String,
        oldPassword: String,
        newPassword: String
    ): Result<Boolean> {
        return roomsRepository.changeRoomPassword(
            roomId = roomId,
            oldPassword = oldPassword,
            newPassword = newPassword
        )
    }
}
