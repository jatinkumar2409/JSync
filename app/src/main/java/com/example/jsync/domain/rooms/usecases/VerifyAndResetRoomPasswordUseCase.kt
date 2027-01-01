package com.example.jsync.domain.rooms.usecases

import com.example.jsync.domain.rooms.repos.RoomsRepository

class VerifyAndResetRoomPasswordUseCase(
    private val roomsRepository: RoomsRepository
) {
    suspend fun execute(
        roomId: String,
        token: String,
        password: String
    ): Result<Boolean> {
        return roomsRepository.verifyAndResetRoomPassword(
            roomId = roomId,
            token = token,
            password = password
        )
    }
}
