package com.example.jsync.data.models.uiStates

import com.example.jsync.data.models.TaskRoomDTO

data class MyRoomsUiState(
    val rooms : List<TaskRoomDTO> = emptyList() ,
    val isLoading : Boolean = false ,
    val error : String? = null
)