package com.example.jsync.presentation.rooms.roomInfo

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
import com.example.jsync.data.room.entities.RoomUser
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.data.room.entities.TaskRoomMember
import com.example.jsync.data.room.entities.TaskRoomSettings
import com.example.jsync.domain.rooms.repos.RoomsRepository
import com.example.jsync.domain.rooms.usecases.RemoveAndBlockUserUseCase
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoomMemberUiModel(
    val member: TaskRoomMember,
    val user: RoomUser? = null
)

data class RoomInfoUiState(
    val isLoading: Boolean = true,
    val room: TaskRoom? = null,
    val members: List<RoomMemberUiModel> = emptyList(),
    val currentUserId: String = "",
    val currentUserProfile: RoomUser? = null,
    val isPasswordVisible: Boolean = false,
    val allowMembersToCreateTasks: Boolean = false,
    val allowMembersToAssignTasks: Boolean = false,
    val initialAllowMembersToCreateTasks: Boolean = false,
    val initialAllowMembersToAssignTasks: Boolean = false,
    val isActionInProgress: Boolean = false,
    val isRoomDeletedOrLeft: Boolean = false,
    val actionMessage: String? = null,
    val error: String? = null
) {
    val hasSettingsChanged: Boolean
        get() = allowMembersToCreateTasks != initialAllowMembersToCreateTasks ||
            allowMembersToAssignTasks != initialAllowMembersToAssignTasks
}

class RoomInfoViewModel(
    private val taskRoomDao: TaskRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val roomUserDao: RoomUserDao,
    private val taskRoomSettingsDao: TaskRoomSettingsDao,
    private val prefDatastore: prefDatastore,
    private val taskForRoomRepo: TaskForRoomRepository,
    private val roomsRepository: RoomsRepository,
    private val removeAndBlockUserUseCase: RemoveAndBlockUserUseCase,
    private val tokenAuthenticator: TokenAuthenticator,
    private val syncSchedular: SyncSchedular
) : ViewModel() {

    private val _uiState = MutableStateFlow(RoomInfoUiState())
    val uiState: StateFlow<RoomInfoUiState> = _uiState.asStateFlow()

    fun loadRoomInfo(roomId: String) {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true) }

                val currentUserId = prefDatastore.userId.first() ?: ""
                val currentUserProfile = if (currentUserId.isNotBlank()) roomUserDao.getUserById(currentUserId) else null
                val room = taskRoomDao.getTaskRoomById(roomId)

                _uiState.update {
                    it.copy(
                        room = room,
                        currentUserId = currentUserId,
                        currentUserProfile = currentUserProfile,
                        isLoading = false
                    )
                }

                // Observe room settings from DB
                launch {
                    taskRoomSettingsDao.observeSettingsForRoom(roomId).collect { settings ->
                        val create = settings?.allowMembersToCreateTasks ?: false
                        val assign = settings?.allowMembersToAssignTasks ?: false
                        _uiState.update { state ->
                            state.copy(
                                allowMembersToCreateTasks = create,
                                allowMembersToAssignTasks = assign,
                                initialAllowMembersToCreateTasks = create,
                                initialAllowMembersToAssignTasks = assign
                            )
                        }
                    }
                }

                // Collect members flow
                taskRoomMemberDao.getMembersForRoom(roomId).collect { memberList ->
                    val userIds = (memberList.map { it.memberId } + currentUserId).filter { it.isNotBlank() }.distinct()
                    val usersList = if (userIds.isNotEmpty()) roomUserDao.getUsersByIdsList(userIds) else emptyList()
                    val userMap = usersList.associateBy { it.userId }

                    val memberUiModels = memberList.map { member ->
                        RoomMemberUiModel(
                            member = member,
                            user = userMap[member.memberId]
                        )
                    }

                    val updatedCurrentProfile = userMap[currentUserId] ?: currentUserProfile

                    _uiState.update { state ->
                        state.copy(
                            members = memberUiModels,
                            currentUserProfile = updatedCurrentProfile
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("RoomInfoVM", "Error loading room info: ${e.message}", e)
                _uiState.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(error = null, actionMessage = null) }
    }

    fun setAllowMembersToCreateTasks(enabled: Boolean) {
        _uiState.update { it.copy(allowMembersToCreateTasks = enabled) }
    }

    fun setAllowMembersToAssignTasks(enabled: Boolean) {
        _uiState.update { it.copy(allowMembersToAssignTasks = enabled) }
    }

    fun updateRoomSettings(roomId: String) {
        viewModelScope.launch {
            val state = _uiState.value
            if (state.isActionInProgress) return@launch
            _uiState.update { it.copy(isActionInProgress = true, error = null, actionMessage = null) }

            val result = roomsRepository.saveRoomSettings(
                roomId = roomId,
                allowMembersToCreateTasks = state.allowMembersToCreateTasks,
                allowMembersToAssignTasks = state.allowMembersToAssignTasks
            )
            result.fold(
                onSuccess = {
                    val existing = taskRoomSettingsDao.getSettingsForRoom(roomId)
                    taskRoomSettingsDao.upsertSettings(
                        TaskRoomSettings(
                            taskRoomId = roomId,
                            allowMembersToCreateTasks = state.allowMembersToCreateTasks,
                            allowMembersToAssignTasks = state.allowMembersToAssignTasks,
                            version = (existing?.version ?: 1L) + 1L,
                            syncState = SYNC_STATE.SYNCED
                        )
                    )
                    _uiState.update {
                        it.copy(
                            isActionInProgress = false,
                            initialAllowMembersToCreateTasks = state.allowMembersToCreateTasks,
                            initialAllowMembersToAssignTasks = state.allowMembersToAssignTasks,
                            actionMessage = "Room settings updated"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isActionInProgress = false,
                            error = error.message ?: "Failed to update room settings"
                        )
                    }
                }
            )
        }
    }

    fun promoteToAdmin(roomId: String, member: TaskRoomMember) {
        viewModelScope.launch {
            if (_uiState.value.isActionInProgress) return@launch
            _uiState.update { it.copy(isActionInProgress = true, error = null, actionMessage = null) }

            roomsRepository.createGroupAdmin(roomId = roomId, memberId = member.memberId).fold(
                onSuccess = {
                    taskRoomMemberDao.upsertMember(member.copy(isAdmin = true, syncState = SYNC_STATE.SYNCED))
                    _uiState.update {
                        it.copy(isActionInProgress = false, actionMessage = "Member promoted to Admin")
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isActionInProgress = false, error = error.message ?: "Failed to promote member")
                    }
                }
            )
        }
    }

    fun demoteFromAdmin(roomId: String, member: TaskRoomMember) {
        viewModelScope.launch {
            if (_uiState.value.isActionInProgress) return@launch
            _uiState.update { it.copy(isActionInProgress = true, error = null, actionMessage = null) }

            roomsRepository.removeAsAdmin(roomId = roomId, memberId = member.memberId).fold(
                onSuccess = {
                    taskRoomMemberDao.upsertMember(member.copy(isAdmin = false, syncState = SYNC_STATE.SYNCED))
                    _uiState.update {
                        it.copy(isActionInProgress = false, actionMessage = "Admin privileges removed")
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isActionInProgress = false, error = error.message ?: "Failed to demote admin")
                    }
                }
            )
        }
    }

    fun removeMemberFromRoom(roomId: String, member: TaskRoomMember) {
        viewModelScope.launch {
            if (_uiState.value.isActionInProgress) return@launch
            _uiState.update { it.copy(isActionInProgress = true, error = null, actionMessage = null) }

            roomsRepository.removeMemberFromRoom(roomId = roomId, memberId = member.memberId).fold(
                onSuccess = {
                    taskRoomMemberDao.deleteMemberByIds(memberId = member.memberId, taskRoomId = roomId)
                    _uiState.update {
                        it.copy(isActionInProgress = false, actionMessage = "Member removed from room")
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isActionInProgress = false, error = error.message ?: "Failed to remove member")
                    }
                }
            )
        }
    }

    fun removeAndBlockMemberFromRoom(roomId: String, member: TaskRoomMember) {
        viewModelScope.launch {
            if (_uiState.value.isActionInProgress) return@launch
            _uiState.update { it.copy(isActionInProgress = true, error = null, actionMessage = null) }

            removeAndBlockUserUseCase.execute(roomId = roomId, member = member).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isActionInProgress = false, actionMessage = "Member removed and blocked from room")
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isActionInProgress = false, error = error.message ?: "Failed to remove and block member")
                    }
                }
            )
        }
    }

    fun leaveRoom(roomId: String) {
        viewModelScope.launch {
            val userId = _uiState.value.currentUserId
            if (userId.isBlank() || _uiState.value.isActionInProgress) return@launch

            _uiState.update { it.copy(isActionInProgress = true, error = null, actionMessage = null) }
            roomsRepository.leaveGroup(roomId).fold(
                onSuccess = {
                    taskRoomMemberDao.deleteMemberByIds(memberId = userId, taskRoomId = roomId)
                    taskRoomDao.deleteTaskRoomById(roomId)
                    _uiState.update { it.copy(isActionInProgress = false, isRoomDeletedOrLeft = true) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isActionInProgress = false, error = error.message ?: "Failed to leave room")
                    }
                }
            )
        }
    }

    fun deleteRoom(roomId: String) {
        viewModelScope.launch {
            if (_uiState.value.isActionInProgress) return@launch
            _uiState.update { it.copy(isActionInProgress = true, error = null, actionMessage = null) }

            roomsRepository.deleteGroup(roomId).fold(
                onSuccess = {
                    taskRoomDao.deleteTaskRoomById(roomId)
                    _uiState.update { it.copy(isActionInProgress = false, isRoomDeletedOrLeft = true) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isActionInProgress = false, error = error.message ?: "Failed to delete room")
                    }
                }
            )
        }
    }
}
