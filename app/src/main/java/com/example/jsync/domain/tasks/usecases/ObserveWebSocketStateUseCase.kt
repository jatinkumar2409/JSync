package com.example.jsync.domain.tasks.usecases

import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.flow.Flow

class ObserveWebSocketStateUseCase(
    private val webSocketsRepo: WebSocketsRepo
) {
    fun execute(): Flow<WebsocketState> {
        return webSocketsRepo.websocketState
    }
}
