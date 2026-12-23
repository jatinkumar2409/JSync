package com.example.jsync.presentation.rooms.roomTasks

import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.ActiveRoomTracker
import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.helpers.toTaskForUi
import com.example.jsync.data.models.TaskForUi
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.domain.tasksForRoom.usecases.AddTaskCompletionForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskCompletionForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.GetRoomCalendarDatesUseCase
import com.example.jsync.domain.tasksForRoom.usecases.LoadTaskCompletionsForRoomServerUseCase
import com.example.jsync.domain.tasksForRoom.usecases.LoadTaskCompletionsForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.LoadTasksForRoomByDateServerUseCase
import com.example.jsync.domain.tasksForRoom.usecases.LoadTasksForRoomByDateUseCase
import com.example.jsync.domain.tasksForRoom.usecases.MarkTaskForRoomCompletionUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RetryTaskCompletionForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RetryTaskForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RoomCalendarDates
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RoomTasksViewModel(
    private val loadTasksForRoomByDateUseCase: LoadTasksForRoomByDateUseCase,
    private val loadTaskCompletionsForRoomUseCase: LoadTaskCompletionsForRoomUseCase,
    private val deleteTaskForRoomUseCase: DeleteTaskForRoomUseCase,
    private val markTaskForRoomCompletionUseCase: MarkTaskForRoomCompletionUseCase,
    private val addTaskCompletionForRoomUseCase: AddTaskCompletionForRoomUseCase,
    private val deleteTaskCompletionForRoomUseCase: DeleteTaskCompletionForRoomUseCase,
    private val retryTaskForRoomUseCase: RetryTaskForRoomUseCase,
    private val retryTaskCompletionForRoomUseCase: RetryTaskCompletionForRoomUseCase,
    private val loadTasksForRoomByDateServerUseCase: LoadTasksForRoomByDateServerUseCase,
    private val loadTaskCompletionsForRoomServerUseCase: LoadTaskCompletionsForRoomServerUseCase,
    private val taskForRoomDao: TaskForRoomDao,
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val networkObserver: NetworkObserver,
    private val webSocketsRepo: WebSocketsRepo,
    private val prefDatastore: prefDatastore,
    private val activeRoomTracker: ActiveRoomTracker,
    private val getRoomCalendarDatesUseCase: GetRoomCalendarDatesUseCase
) : ViewModel() {

    val websocketState = webSocketsRepo.websocketState

    private val _currentRoomId = MutableStateFlow("")
    val currentRoomId = _currentRoomId.asStateFlow()

    private val _selectedDate = MutableStateFlow(System.currentTimeMillis())
    val selectedDate = _selectedDate.asStateFlow()

    private val _networkStatus = MutableStateFlow(false)
    val networkStatus = _networkStatus.asStateFlow()

    val tags = mutableStateListOf("Undone", "Meeting", "General")
    val selectedTags = mutableStateListOf<String>()

    private val _errorFlow = MutableSharedFlow<String>()
    val errorFlow: SharedFlow<String> = _errorFlow.asSharedFlow()

    val calendarDates: StateFlow<RoomCalendarDates> = combine(
        _currentRoomId,
        prefDatastore.userId
    ) { roomId, userId ->
        roomId to (userId ?: "")
    }.flatMapLatest { (roomId, userId) ->
        if (roomId.isBlank()) flowOf(RoomCalendarDates())
        else getRoomCalendarDatesUseCase.execute(roomId, userId)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        RoomCalendarDates()
    )

    private val rawTasksForSelectedDay = combine(_currentRoomId, _selectedDate) { roomId, date ->
        roomId to date
    }.flatMapLatest { (roomId, date) ->
        if (roomId.isBlank()) flowOf(emptyList())
        else loadTasksForRoomByDateUseCase.execute(roomId, date)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val completionsForSelectedDay = combine(_currentRoomId, _selectedDate) { roomId, date ->
        roomId to date
    }.flatMapLatest { (roomId, date) ->
        if (roomId.isBlank()) flowOf(emptyList())
        else loadTaskCompletionsForRoomUseCase.executeOfDate(roomId, date)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val tasksOfDate: StateFlow<List<TaskForUi>> = combine(
        rawTasksForSelectedDay,
        completionsForSelectedDay
    ) { taskItems, completions ->
        taskItems.map { item ->
            val task = item.task
            val isRecurring = task.type == 2
            val completion = completions.firstOrNull { it.taskForRoomId == task.id }
            val isDone = if (isRecurring) (completion != null) else task.hasDone

            val computedSyncState = if (isRecurring) {
                if (completion == null) task.syncState else {
                    if (completion.syncState == SYNC_STATE.TO_BE_DELETED) SYNC_STATE.TO_DELETE_TASK_COMPLETION
                    else if (completion.syncState == SYNC_STATE.TO_BE_CREATED) SYNC_STATE.TO_ADD_TASK_COMPLETION
                    else SYNC_STATE.SYNCED
                }
            } else {
                task.syncState
            }

            // Auto-collect tags
            if (task.tags.isNotBlank()) {
                task.tags.split(",").forEach { tag ->
                    val trimmed = tag.trim()
                    if (trimmed.isNotBlank() && trimmed !in tags) {
                        tags.add(trimmed)
                    }
                }
            }

            task.toTaskForUi(syncState = computedSyncState).copy(
                hasDone = isDone,
                unreadDiscussionCount = item.unreadMessagesCount
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    init {
        observeNetwork()
    }

    fun setRoomId(roomId: String) {
        _currentRoomId.value = roomId
        activeRoomTracker.setCurrentRoomId(roomId)
    }

    fun selectDate(millis: Long) {
        _selectedDate.value = millis
        activeRoomTracker.setCurrentDate(millis)
    }

    fun clearActiveRoom() {
        activeRoomTracker.clear()
    }

    fun markTasksAsReadForDate(
        roomId: String = _currentRoomId.value,
        dateMillis: Long = _selectedDate.value
    ) {
        if (roomId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val startOfDay = timeHelper.getStartOfDay(dateMillis)
            val endOfDay = timeHelper.getEndOfDay(dateMillis)
            taskForRoomDao.markTasksAsReadForRoomByDate(roomId, startOfDay, endOfDay)
        }
    }

    fun observeNetwork() {
        viewModelScope.launch(Dispatchers.IO) {
            networkObserver.observeNetwork().collect { isConnected ->
                _networkStatus.value = isConnected
            }
        }
    }

    fun loadRoomTasksFromServer() {
        val roomId = _currentRoomId.value
        val date = _selectedDate.value
        if (roomId.isBlank()) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val startOfDay = timeHelper.getStartOfDay(date)
                val endOfDay = timeHelper.getEndOfDay(date)

                loadTasksForRoomByDateServerUseCase.execute(roomId, startOfDay, endOfDay) { err ->
                    viewModelScope.launch { _errorFlow.emit(err) }
                }

                loadTaskCompletionsForRoomServerUseCase.execute(roomId, startOfDay, endOfDay) { err ->
                    viewModelScope.launch { _errorFlow.emit(err) }
                }
            } catch (e: Exception) {
                _errorFlow.emit(e.message ?: "Failed to refresh room tasks")
            }
        }
    }

    fun deleteTask(taskForRoom: TaskForRoom) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                deleteTaskForRoomUseCase.execute(taskForRoom)
            } catch (e: Exception) {
                _errorFlow.emit(e.message ?: "Failed to delete task")
            }
        }
    }

    fun deleteTaskLocally(taskForRoom: TaskForRoom) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                taskForRoomDao.deleteTaskForRoom(taskForRoom)
            } catch (e: Exception) {
                _errorFlow.emit(e.message ?: "Failed to delete task locally")
            }
        }
    }

    fun toggleTaskCompletion(taskForRoom: TaskForRoom, isCompleted: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val currentUserId = prefDatastore.userId.first() ?: ""
                if (taskForRoom.type != 2) {
                    // Default / Non-recurring task: mark or unmark completion via dedicated UseCase
                    if (isCompleted) {
                        markTaskForRoomCompletionUseCase.markAsCompleted(taskForRoom)
                    } else {
                        markTaskForRoomCompletionUseCase.unmarkAsCompleted(taskForRoom)
                    }
                } else {
                    // Recurring task (type == 2): create/delete TaskCompletionForRoom record
                    if (isCompleted) {
                        val completion = TaskCompletionForRoom(
                            taskForRoomId = taskForRoom.id,
                            completedBy = currentUserId.ifBlank { taskForRoom.creatorId },
                            completionDate = selectedDate.value,
                            version = 1L,
                            syncState = SYNC_STATE.TO_BE_CREATED
                        )
                        addTaskCompletionForRoomUseCase.execute(completion)
                    } else {
                        val completions = completionsForSelectedDay.value
                        val completion = completions.firstOrNull { it.taskForRoomId == taskForRoom.id }
                        if (completion != null) {
                            deleteTaskCompletionForRoomUseCase.execute(completion)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("RoomTasksViewModel", "Error toggling task completion: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to toggle task completion")
            }
        }
    }

    fun retrySync(taskForRoom: TaskForRoom, completion: TaskCompletionForRoom? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                retryTaskForRoomUseCase.execute(taskForRoom)
                if (completion != null) {
                    retryTaskCompletionForRoomUseCase.execute(completion)
                }
            } catch (e: Exception) {
                _errorFlow.emit(e.message ?: "Failed to retry sync")
            }
        }
    }

    fun getRawRoomTaskById(taskId: String): TaskForRoom? {
        return rawTasksForSelectedDay.value.firstOrNull { it.task.id == taskId }?.task
    }

    fun addTag(tag: String) {
        val trimmed = tag.trim()
        if (trimmed.isNotBlank() && trimmed !in tags) {
            tags.add(trimmed)
        }
    }
}
