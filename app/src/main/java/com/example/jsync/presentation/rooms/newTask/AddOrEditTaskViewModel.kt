package com.example.jsync.presentation.rooms.newTask

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.buildAssigneeEntity
import com.example.jsync.core.helpers.buildTaskForRoom
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
import com.example.jsync.data.room.entities.RoomUser
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.data.room.entities.TaskRoomMember
import com.example.jsync.domain.tasksForRoom.usecases.AddTaskForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.AssignUserToTaskUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RemoveTaskAssignmentUseCase
import com.example.jsync.domain.tasksForRoom.usecases.UpdateTaskForRoomUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssigneeMemberUiModel(
    val member: TaskRoomMember,
    val user: RoomUser? = null,
    val isAssigned: Boolean = false
)

data class AddOrEditTaskUiState(
    val isLoading: Boolean = true,
    val isEditMode: Boolean = false,
    val roomId: String = "",
    val taskId: String? = null,
    val currentUserId: String = "",
    val currentUserProfile: RoomUser? = null,
    val taskName: String = "",
    val contextText: String = "",
    val priority: Int = 1,
    val taskType: Int = 1,
    val dueAt: Long? = null,
    val expiryTime: Long? = null,
    val tags: List<String> = emptyList(),
    val availableTags: List<String> = listOf("Meeting", "Home", "General", "Urgent"),
    val roomMembers: List<AssigneeMemberUiModel> = emptyList(),
    val canAddTask: Boolean = true,
    val canAssignTask: Boolean = true,
    val existingTask: TaskForRoom? = null,
    val initialAssignedMemberIds: Set<String> = emptySet(),
    val selectedAssignedMemberIds: Set<String> = emptySet(),
    val isSaving: Boolean = false,
    val isSaveSuccess: Boolean = false,
    val error: String? = null
)

class AddOrEditTaskViewModel(
    private val taskRoomDao: TaskRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val roomUserDao: RoomUserDao,
    private val taskForRoomDao: TaskForRoomDao,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val taskRoomSettingsDao: TaskRoomSettingsDao,
    private val addTaskForRoomUseCase: AddTaskForRoomUseCase,
    private val updateTaskForRoomUseCase: UpdateTaskForRoomUseCase,
    private val assignUserToTaskUseCase: AssignUserToTaskUseCase,
    private val removeTaskAssignmentUseCase: RemoveTaskAssignmentUseCase,
    private val prefDatastore: prefDatastore
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddOrEditTaskUiState())
    val uiState: StateFlow<AddOrEditTaskUiState> = _uiState.asStateFlow()

    fun loadTaskData(roomId: String, taskId: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(isLoading = true, roomId = roomId, taskId = taskId, isEditMode = !taskId.isNullOrBlank()) }

                val currentUserId = prefDatastore.userId.first() ?: ""
                val room = taskRoomDao.getTaskRoomById(roomId)
                val settings = taskRoomSettingsDao.getSettingsForRoom(roomId)
                val membersList = taskRoomMemberDao.getMembersForRoom(roomId).first()

                val userIds = (membersList.map { it.memberId } + currentUserId).filter { it.isNotBlank() }.distinct()
                val usersList = if (userIds.isNotEmpty()) roomUserDao.getUsersByIdsList(userIds) else emptyList()
                val userMap = usersList.associateBy { it.userId }

                val currentMember = membersList.firstOrNull { it.memberId == currentUserId }
                val isCreator = room != null && room.creatorId == currentUserId
                val isActiveMember = currentMember != null && currentMember.removedOn == null
                val isAdmin = isCreator || (isActiveMember && currentMember.isAdmin)
                val canAdd = isAdmin || (isActiveMember && settings?.allowMembersToCreateTasks == true)
                val canAssign = isAdmin || (isActiveMember && settings?.allowMembersToAssignTasks == true)

                var existingTask: TaskForRoom? = null
                var initialAssignedIds = emptySet<String>()

                if (!taskId.isNullOrBlank()) {
                    existingTask = taskForRoomDao.getTaskForRoomById(taskId)
                    val existingAssignees = taskAssigneeForRoomDao.getAssigneesForTaskSync(taskId)
                    initialAssignedIds = existingAssignees.map { it.assigneeId }.toSet()
                }

                val roomTasks = taskForRoomDao.getTasksForRoom(roomId).first()
                val initialTags = existingTask?.tags
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    ?: emptyList()
                val roomCustomTags = roomTasks
                    .flatMap { it.tags.split(",") }
                    .map { it.trim() }
                    .filter { it.isNotBlank() }

                val memberUiModels = membersList.map { member ->
                    AssigneeMemberUiModel(
                        member = member,
                        user = userMap[member.memberId],
                        isAssigned = member.memberId in initialAssignedIds
                    )
                }

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        currentUserId = currentUserId,
                        currentUserProfile = userMap[currentUserId],
                        existingTask = existingTask,
                        taskName = existingTask?.taskName ?: "",
                        contextText = existingTask?.context ?: "",
                        priority = existingTask?.priority ?: 1,
                        taskType = existingTask?.type ?: 1,
                        dueAt = existingTask?.dueAt,
                        expiryTime = existingTask?.expiryTime,
                        tags = initialTags,
                        availableTags = (state.availableTags + roomCustomTags + initialTags).distinct(),
                        canAddTask = canAdd,
                        canAssignTask = canAssign,
                        initialAssignedMemberIds = initialAssignedIds,
                        selectedAssignedMemberIds = initialAssignedIds,
                        roomMembers = memberUiModels
                    )
                }
            } catch (e: Exception) {
                Log.e("AddOrEditTaskVM", "Error loading task data: ${e.message}", e)
                _uiState.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    fun updateTaskName(name: String) {
        _uiState.update { it.copy(taskName = name, error = null) }
    }

    fun updateContextText(context: String) {
        _uiState.update { it.copy(contextText = context) }
    }

    fun updatePriority(priority: Int) {
        _uiState.update { it.copy(priority = priority) }
    }

    fun updateTaskType(type: Int) {
        _uiState.update { it.copy(taskType = type) }
    }

    fun updateDueAt(dueAt: Long?) {
        _uiState.update { it.copy(dueAt = dueAt) }
    }

    fun updateExpiryTime(expiryTime: Long?) {
        _uiState.update { it.copy(expiryTime = expiryTime, error = null) }
    }

    fun toggleTag(tag: String) {
        _uiState.update { state ->
            val currentTags = state.tags.toMutableList()
            if (tag in currentTags) {
                currentTags.remove(tag)
            } else {
                currentTags.add(tag)
            }
            state.copy(tags = currentTags)
        }
    }

    fun addCustomTag(tag: String) {
        val trimmed = tag.trim()
        if (trimmed.isNotBlank()) {
            _uiState.update { state ->
                val available = state.availableTags.toMutableList()
                if (trimmed !in available) available.add(trimmed)
                val currentTags = state.tags.toMutableList()
                if (trimmed !in currentTags) currentTags.add(trimmed)
                state.copy(availableTags = available, tags = currentTags)
            }
        }
    }

    fun toggleMemberAssignment(memberId: String) {
        if (!_uiState.value.canAssignTask) return
        _uiState.update { state ->
            val currentSelected = state.selectedAssignedMemberIds.toMutableSet()
            if (memberId in currentSelected) {
                currentSelected.remove(memberId)
            } else {
                currentSelected.add(memberId)
            }
            val updatedMembers = state.roomMembers.map { model ->
                if (model.member.memberId == memberId) {
                    model.copy(isAssigned = memberId in currentSelected)
                } else {
                    model
                }
            }
            state.copy(selectedAssignedMemberIds = currentSelected, roomMembers = updatedMembers)
        }
    }

    fun saveTask(belongsToDate: Long = System.currentTimeMillis()) {
        val currentState = _uiState.value
        if (currentState.taskName.isBlank()) {
            _uiState.update { it.copy(error = "Task Name cannot be empty") }
            return
        }
        if (currentState.taskType == 0 && currentState.expiryTime == null) {
            _uiState.update { it.copy(error = "Please select an expiry date and time for expirable tasks") }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(isSaving = true, error = null) }

                val taskEntity = buildTaskForRoom(
                    id = currentState.taskId ?: "",
                    taskRoomId = currentState.roomId,
                    taskName = currentState.taskName.trim(),
                    context = currentState.contextText.trim(),
                    creatorId = currentState.currentUserId,
                    dueAt = currentState.dueAt,
                    type = currentState.taskType,
                    priority = currentState.priority,
                    hasDone = currentState.existingTask?.hasDone ?: false,
                    tags = currentState.tags.joinToString(","),
                    belongsToDate = belongsToDate,
                    expiryTime = if (currentState.taskType == 0) currentState.expiryTime else null,
                    version = currentState.existingTask?.version ?: 1L
                )

                if (currentState.isEditMode) {
                    updateTaskForRoomUseCase.execute(taskEntity)

                    // Handle task assignments if user is allowed to assign tasks
                    if (currentState.canAssignTask) {
                        val newlyAssigned = currentState.selectedAssignedMemberIds - currentState.initialAssignedMemberIds
                        val removedAssigned = currentState.initialAssignedMemberIds - currentState.selectedAssignedMemberIds

                        newlyAssigned.forEach { assigneeId ->
                            val assigneeEntity = buildAssigneeEntity(
                                taskRoomId = currentState.roomId,
                                taskForRoomId = taskEntity.id,
                                assigneeId = assigneeId,
                                assignedBy = currentState.currentUserId
                            )
                            assignUserToTaskUseCase.execute(assigneeEntity)
                        }

                        removedAssigned.forEach { assigneeId ->
                            val assigneeEntity = buildAssigneeEntity(
                                taskRoomId = currentState.roomId,
                                taskForRoomId = taskEntity.id,
                                assigneeId = assigneeId,
                                assignedBy = currentState.currentUserId
                            )
                            removeTaskAssignmentUseCase.execute(assigneeEntity)
                        }
                    }
                } else {
                    val assigneeEntities = if (currentState.canAssignTask) {
                        currentState.selectedAssignedMemberIds.map { assigneeId ->
                            buildAssigneeEntity(
                                taskRoomId = currentState.roomId,
                                taskForRoomId = taskEntity.id,
                                assigneeId = assigneeId,
                                assignedBy = currentState.currentUserId
                            )
                        }
                    } else {
                        emptyList()
                    }
                    addTaskForRoomUseCase.execute(taskEntity, assigneeEntities)
                }

                _uiState.update { it.copy(isSaving = false, isSaveSuccess = true) }
            } catch (e: Exception) {
                Log.e("AddOrEditTaskVM", "Error saving room task: ${e.message}", e)
                _uiState.update { it.copy(isSaving = false, error = e.message) }
            }
        }
    }
}
