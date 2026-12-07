package com.example.jsync.presentation.rooms.newroom

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.models.JoinTaskRoomDTO
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.domain.rooms.usecases.AddRoomUseCase
import com.example.jsync.domain.rooms.usecases.JoinRoomUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewRoomUiState(
    val selectedTab: Int = 0,
    val createTitle: String = "",
    val createId: String = "",
    val createPassword: String = "",
    val joinId: String = "",
    val joinPassword: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false
)

class NewRoomViewModel(
    private val addRoomUseCase: AddRoomUseCase,
    private val joinRoomUseCase: JoinRoomUseCase,
    private val prefDatastore: prefDatastore
) : ViewModel() {

    private val _uiState = MutableStateFlow(NewRoomUiState())
    val uiState = _uiState.asStateFlow()

    fun selectTab(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex, error = null) }
    }

    fun updateCreateTitle(title: String) {
        _uiState.update { it.copy(createTitle = title) }
    }

    fun updateCreateId(id: String) {
        _uiState.update { it.copy(createId = id) }
    }

    fun updateCreatePassword(password: String) {
        _uiState.update { it.copy(createPassword = password) }
    }

    fun updateJoinId(id: String) {
        _uiState.update { it.copy(joinId = id) }
    }

    fun updateJoinPassword(password: String) {
        _uiState.update { it.copy(joinPassword = password) }
    }

    fun createRoom() {
        val currentState = _uiState.value
        if (currentState.createTitle.isBlank()) {
            _uiState.update { it.copy(error = "Room title cannot be empty") }
            return
        }
        if (currentState.createId.isBlank()) {
            _uiState.update { it.copy(error = "Room ID cannot be empty") }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val userId = prefDatastore.userId.first() ?: ""
            val taskRoom = TaskRoom(
                id = currentState.createId.trim(),
                creatorId = userId,
                title = currentState.createTitle.trim(),
                password = currentState.createPassword.trim(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                syncState = SYNC_STATE.UNSYNCED
            )

            val result = addRoomUseCase.execute(taskRoom)
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, isSuccess = true, error = null) }
            }.onFailure { exception ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = exception.message ?: "Failed to create room"
                    )
                }
            }
        }
    }

    fun joinRoom() {
        val currentState = _uiState.value
        if (currentState.joinId.isBlank()) {
            _uiState.update { it.copy(error = "Room ID cannot be empty") }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val joinDTO = JoinTaskRoomDTO(
                roomId = currentState.joinId.trim(),
                password = currentState.joinPassword.trim()
            )

            val result = joinRoomUseCase.execute(joinDTO)
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, isSuccess = true, error = null) }
            }.onFailure { exception ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = exception.message ?: "Failed to join room"
                    )
                }
            }
        }
    }
}
