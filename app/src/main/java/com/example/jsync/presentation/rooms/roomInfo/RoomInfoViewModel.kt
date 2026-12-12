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
    val isActionInProgress: Boolean = false,
    val isRoomDeletedOrLeft: Boolean = false,
    val error: String? = null
)

class RoomInfoViewModel(
    private val taskRoomDao: TaskRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val roomUserDao: RoomUserDao,
    private val taskRoomSettingsDao: TaskRoomSettingsDao,
    private val prefDatastore: prefDatastore,
    private val taskForRoomRepo: TaskForRoomRepository,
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
                        _uiState.update { state ->
                            state.copy(
                                allowMembersToCreateTasks = settings?.allowMembersToCreateTasks ?: false,
                                allowMembersToAssignTasks = settings?.allowMembersToAssignTasks ?: false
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

    fun setAllowMembersToCreateTasks(enabled: Boolean) {
        _uiState.update { it.copy(allowMembersToCreateTasks = enabled) }
        viewModelScope.launch {
            val roomId = _uiState.value.room?.id ?: return@launch
            val existing = taskRoomSettingsDao.getSettingsForRoom(roomId)
            val updated = TaskRoomSettings(
                taskRoomId = roomId,
                allowMembersToCreateTasks = enabled,
                allowMembersToAssignTasks = _uiState.value.allowMembersToAssignTasks,
                version = (existing?.version ?: 1L) + 1L,
                syncState = SYNC_STATE.TO_BE_UPDATED
            )
            taskRoomSettingsDao.upsertSettings(updated)
        }
    }

    fun setAllowMembersToAssignTasks(enabled: Boolean) {
        _uiState.update { it.copy(allowMembersToAssignTasks = enabled) }
        viewModelScope.launch {
            val roomId = _uiState.value.room?.id ?: return@launch
            val existing = taskRoomSettingsDao.getSettingsForRoom(roomId)
            val updated = TaskRoomSettings(
                taskRoomId = roomId,
                allowMembersToCreateTasks = _uiState.value.allowMembersToCreateTasks,
                allowMembersToAssignTasks = enabled,
                version = (existing?.version ?: 1L) + 1L,
                syncState = SYNC_STATE.TO_BE_UPDATED
            )
            taskRoomSettingsDao.upsertSettings(updated)
        }
    }

    fun leaveRoom(roomId: String) {
        viewModelScope.launch {
            val userId = _uiState.value.currentUserId
            val room = _uiState.value.room
            if (userId.isBlank() || room == null) return@launch

            try {
                _uiState.update { it.copy(isActionInProgress = true) }

                // Delete local room member & room
                taskRoomMemberDao.deleteMemberByIds(memberId = userId, taskRoomId = roomId)
                taskRoomDao.deleteTaskRoomById(roomId)

                syncSchedular.enqueueSyncForRooms()

                // Attempt server call
                try {
                    RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                        taskForRoomRepo.removeTaskRoomMember(
                            memberId = userId,
                            taskRoomId = roomId,
                            version = room.version
                        )
                    }
                } catch (e: Exception) {
                    Log.w("RoomInfoVM", "Server leave room call failed (WorkManager will sync): ${e.message}")
                }

                _uiState.update { it.copy(isActionInProgress = false, isRoomDeletedOrLeft = true) }
            } catch (e: Exception) {
                Log.e("RoomInfoVM", "Error leaving room: ${e.message}", e)
                _uiState.update { it.copy(isActionInProgress = false, error = e.message) }
            }
        }
    }

    fun deleteRoom(roomId: String) {
        viewModelScope.launch {
            val room = _uiState.value.room ?: return@launch
            try {
                _uiState.update { it.copy(isActionInProgress = true) }

                // Delete local room
                taskRoomDao.deleteTaskRoomById(roomId)

                syncSchedular.enqueueSyncForRooms()

                // Attempt server call
                try {
                    RetryRequest.callWithRetry(authenticator = tokenAuthenticator, maxRetries = 2) {
                        taskForRoomRepo.removeTaskRoom(taskRoomId = roomId, version = room.version)
                    }
                } catch (e: Exception) {
                    Log.w("RoomInfoVM", "Server delete room call failed (WorkManager will sync): ${e.message}")
                }

                _uiState.update { it.copy(isActionInProgress = false, isRoomDeletedOrLeft = true) }
            } catch (e: Exception) {
                Log.e("RoomInfoVM", "Error deleting room: ${e.message}", e)
                _uiState.update { it.copy(isActionInProgress = false, error = e.message) }
            }
        }
    }
}
