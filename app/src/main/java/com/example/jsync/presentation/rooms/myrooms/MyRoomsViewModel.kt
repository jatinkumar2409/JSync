package com.example.jsync.presentation.rooms.myrooms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.toTaskRoomDto
import com.example.jsync.data.models.uiStates.MyRoomUiModel
import com.example.jsync.data.models.uiStates.MyRoomsUiState
import com.example.jsync.domain.rooms.usecases.LoadRoomsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MyRoomsViewModel(
    private val loadRoomsUseCase: LoadRoomsUseCase
) : ViewModel() {

    private val uiState_ = MutableStateFlow(MyRoomsUiState())
    val uiState = uiState_.asStateFlow()

    init {
        loadMyRooms()
    }

    fun loadMyRooms() {
        viewModelScope.launch(Dispatchers.IO) {
            uiState_.update { it.copy(isLoading = true, error = null) }
            loadRoomsUseCase.execute()
                .catch { exception ->
                    uiState_.update {
                        it.copy(
                            isLoading = false,
                            error = exception.message ?: "Failed to load rooms"
                        )
                    }
                }
                .collect { roomItems ->
                    val roomUiModels = roomItems.map { item ->
                        MyRoomUiModel(
                            room = item.room.toTaskRoomDto(),
                            unreadUpdatesCount = item.unreadTasksCount
                        )
                    }
                    uiState_.update {
                        it.copy(
                            rooms = roomUiModels,
                            isLoading = false,
                            error = null
                        )
                    }
                }
        }
    }
}
