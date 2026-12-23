package com.example.jsync.presentation.tasks.taskDetails

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.ActiveRoomTracker
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.entities.RoomUser
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo
import com.example.jsync.domain.tasks.usecases.DeleteTaskUseCase
import com.example.jsync.domain.tasksForRoom.usecases.AddTaskCompletionForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskCompletionForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskForRoomUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssignedUserUiModel(
    val userId: String,
    val name: String,
    val email: String,
    val profile: String = ""
)

data class TaskDetailsUiState(
    val isLoading: Boolean = true,
    val taskId: String = "",
    val roomId: String? = null,
    val roomTitle: String? = null,
    val isRoomTask: Boolean = false,
    val taskName: String = "",
    val contextText: String = "",
    val dueAt: Long? = null,
    val belongsToDate: Long = 0L,
    val expiryTime: Long? = null,
    val priority: Int = 1,
    val taskType: Int = 1,
    val tagsList: List<String> = emptyList(),
    val hasDone: Boolean = false,
    val syncState: SYNC_STATE = SYNC_STATE.SYNCED,
    val updatedAt: Long = 0L,
    val creatorName: String = "",
    val assignedUsers: List<AssignedUserUiModel> = emptyList(),
    val rawPersonalTask: TaskEntity? = null,
    val rawRoomTask: TaskForRoom? = null,
    val error: String? = null,
    val isDeleted: Boolean = false
)

class TaskDetailsViewModel(
    private val taskDao: TaskDao,
    private val taskCompletionDao: TaskCompletionDao,
    private val taskForRoomDao: TaskForRoomDao,
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val taskRoomDao: TaskRoomDao,
    private val roomUserDao: RoomUserDao,
    private val taskForRoomDiscussionMessageDao: TaskForRoomDiscussionMessageDao,
    private val deleteTaskUseCase: DeleteTaskUseCase,
    private val deleteTaskForRoomUseCase: DeleteTaskForRoomUseCase,
    private val addTaskCompletionForRoomUseCase: AddTaskCompletionForRoomUseCase,
    private val deleteTaskCompletionForRoomUseCase: DeleteTaskCompletionForRoomUseCase,
    private val taskCompletionRepo: TaskCompletionRepo,
    private val prefDatastore: prefDatastore,
    private val activeRoomTracker: ActiveRoomTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow(TaskDetailsUiState())
    val uiState: StateFlow<TaskDetailsUiState> = _uiState.asStateFlow()

    private val _errorFlow = MutableSharedFlow<String>()
    val errorFlow: SharedFlow<String> = _errorFlow.asSharedFlow()

    fun loadTaskDetails(taskId: String, roomId: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(isLoading = true, taskId = taskId, roomId = roomId) }

                if (!roomId.isNullOrBlank()) {
                    activeRoomTracker.setCurrentTaskForRoomId(taskId)
                    // Load Room Task
                    val roomTask = taskForRoomDao.getTaskForRoomById(taskId)
                    val roomInfo = taskRoomDao.getTaskRoomById(roomId)
                    val completions = taskCompletionForRoomDao.getTaskCompletionsForRoom(roomId).first()
                    val isDone = completions.any { it.taskForRoomId == taskId }

                    val assigneesList = taskAssigneeForRoomDao.getAssigneesForTaskSync(taskId)
                    val assigneeUserIds = assigneesList.map { it.assigneeId }.distinct()
                    val roomUsers = if (assigneeUserIds.isNotEmpty()) roomUserDao.getUsersByIdsList(assigneeUserIds) else emptyList()
                    val userMap = roomUsers.associateBy { it.userId }

                    val assignedUiModels = assigneesList.map { assignee ->
                        val user = userMap[assignee.assigneeId]
                        AssignedUserUiModel(
                            userId = assignee.assigneeId,
                            name = user?.name?.ifBlank { "User" } ?: "User",
                            email = user?.email ?: "",
                            profile = user?.profile ?: ""
                        )
                    }

                    val creatorUser = roomUserDao.getUsersByIdsList(listOf(roomTask?.creatorId ?: "")).firstOrNull()

                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRoomTask = true,
                            roomTitle = roomInfo?.title,
                            rawRoomTask = roomTask,
                            taskName = roomTask?.taskName ?: "Untitled Room Task",
                            contextText = roomTask?.context ?: "",
                            dueAt = roomTask?.dueAt,
                            belongsToDate = roomTask?.belongsToDate ?: System.currentTimeMillis(),
                            expiryTime = roomTask?.expiryTime,
                            priority = roomTask?.priority ?: 1,
                            taskType = roomTask?.type ?: 1,
                            tagsList = roomTask?.tags?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList(),
                            hasDone = isDone,
                            syncState = roomTask?.syncState ?: SYNC_STATE.SYNCED,
                            updatedAt = roomTask?.updatedAt ?: 0L,
                            creatorName = creatorUser?.name ?: roomTask?.creatorId ?: "",
                            assignedUsers = assignedUiModels
                        )
                    }
                } else {
                    // Load Personal Task
                    val personalTask = taskDao.getTaskById(taskId)
                    val userId = prefDatastore.userId.first() ?: ""
                    val completions = taskCompletionDao.getTaskCompletionOfDate(
                        startDate = 0L,
                        endDate = System.currentTimeMillis() + 8640000000L,
                        userId = userId
                    ).first()
                    val isDone = completions.any { it.taskId == taskId }

                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRoomTask = false,
                            rawPersonalTask = personalTask,
                            taskName = personalTask?.taskName ?: "Untitled Task",
                            contextText = "",
                            dueAt = personalTask?.dueAt,
                            belongsToDate = personalTask?.belongsToDate ?: System.currentTimeMillis(),
                            expiryTime = personalTask?.expiryTime,
                            priority = personalTask?.priority ?: 1,
                            taskType = personalTask?.type ?: 1,
                            tagsList = personalTask?.tags?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList(),
                            hasDone = isDone,
                            syncState = personalTask?.syncState ?: SYNC_STATE.SYNCED,
                            updatedAt = personalTask?.updatedAt ?: 0L
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("TaskDetailsVM", "Error loading task details: ${e.message}", e)
                _uiState.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    fun toggleCompletion() {
        val currentState = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (currentState.isRoomTask && currentState.rawRoomTask != null) {
                    val task = currentState.rawRoomTask
                    if (currentState.hasDone) {
                        val completion = taskCompletionForRoomDao.getTaskCompletionForRoomById(task.id)
                        if (completion != null) {
                            deleteTaskCompletionForRoomUseCase.execute(completion)
                        }
                    } else {
                        val completion = TaskCompletionForRoom(
                            taskForRoomId = task.id,
                            completedBy = task.creatorId,
                            completionDate = System.currentTimeMillis(),
                            syncState = SYNC_STATE.TO_BE_CREATED
                        )
                        addTaskCompletionForRoomUseCase.execute(completion)
                    }
                    _uiState.update { it.copy(hasDone = !it.hasDone) }
                } else if (currentState.rawPersonalTask != null) {
                    val task = currentState.rawPersonalTask
                    if (currentState.hasDone) {
                        val completion = taskCompletionDao.getTaskCompletionById(task.id)
                        if (completion != null) {
                            taskCompletionRepo.deleteTaskCompletion(completion)
                        }
                    } else {
                        val completion = TaskCompletion(
                            taskId = task.id,
                            completionDate = System.currentTimeMillis(),
                            syncState = SYNC_STATE.TO_BE_CREATED
                        )
                        taskCompletionRepo.addTaskCompletion(completion)
                    }
                    _uiState.update { it.copy(hasDone = !it.hasDone) }
                }
            } catch (e: Exception) {
                Log.e("TaskDetailsVM", "Error toggling completion: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to toggle task completion")
            }
        }
    }

    fun clearCurrentTaskId() {
        activeRoomTracker.clearCurrentTaskForRoomId()
    }

    fun markDiscussionMessagesAsRead(taskId: String) {
        if (taskId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            taskForRoomDiscussionMessageDao.markMessagesAsReadForTask(taskId)
        }
    }

    fun deleteTask() {
        val currentState = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (currentState.isRoomTask && currentState.rawRoomTask != null) {
                    deleteTaskForRoomUseCase.execute(currentState.rawRoomTask)
                } else if (currentState.rawPersonalTask != null) {
                    deleteTaskUseCase.execute(currentState.rawPersonalTask)
                }
                _uiState.update { it.copy(isDeleted = true) }
            } catch (e: Exception) {
                Log.e("TaskDetailsVM", "Error deleting task: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to delete task")
            }
        }
    }
}
