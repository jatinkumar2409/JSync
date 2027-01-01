package com.example.jsync.presentation.rooms.myrooms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.toTaskRoomDto
import com.example.jsync.data.models.uiStates.MyRoomUiModel
import com.example.jsync.data.models.uiStates.MyRoomsUiState
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.domain.rooms.usecases.LoadRoomsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MyRoomsViewModel(
    private val loadRoomsUseCase: LoadRoomsUseCase,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val prefDatastore: prefDatastore
) : ViewModel() {

    private val uiState_ = MutableStateFlow(MyRoomsUiState())
    val uiState = uiState_.asStateFlow()

    init {
        loadMyRooms()
    }

    fun loadMyRooms() {
        viewModelScope.launch(Dispatchers.IO) {
            uiState_.update { it.copy(isLoading = true, error = null) }
            val currentUserId = prefDatastore.userId.firstOrNull().orEmpty()
            val activeRoomIdsFlow = if (currentUserId.isBlank()) {
                flowOf(emptyList())
            } else {
                taskRoomMemberDao.getActiveRoomIdsForMember(currentUserId)
            }
            combine(
                loadRoomsUseCase.execute(),
                activeRoomIdsFlow
            ) { roomItems, activeRoomIds ->
                val activeRoomIdSet = activeRoomIds.toSet()
                roomItems.map { item ->
                    val isRemoved = currentUserId.isNotBlank() &&
                        !item.room.isDeleted &&
                        item.room.id !in activeRoomIdSet
                    MyRoomUiModel(
                        room = item.room.toTaskRoomDto(),
                        unreadUpdatesCount = item.unreadTasksCount,
                        isRemoved = isRemoved
                    )
                }
            }
                .catch { exception ->
                    uiState_.update {
                        it.copy(
                            isLoading = false,
                            error = exception.message ?: "Failed to load rooms"
                        )
                    }
                }
                .collect { roomUiModels ->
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
