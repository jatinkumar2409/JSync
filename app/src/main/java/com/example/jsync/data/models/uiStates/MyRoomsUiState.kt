package com.example.jsync.data.models.uiStates

import com.example.jsync.data.models.TaskRoomDTO

data class MyRoomUiModel(
    val room: TaskRoomDTO,
    val unreadUpdatesCount: Int = 0
)

data class MyRoomsUiState(
    val rooms: List<MyRoomUiModel> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)
