package com.example.jsync.presentation.rooms.roomTasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.WeekTimeline
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.domain.tasksForRoom.usecases.LoadTaskCompletionsForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.LoadTasksForRoomByDateUseCase
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

data class RoomTasksUiState(
    val roomId: String = "",
    val weekTimeline: WeekTimeline = timeHelper.getCurrentWeekTimeline(),
    val selectedDayMillis: Long = System.currentTimeMillis(),
    val tasksForDay: List<TaskForRoom> = emptyList(),
    val completionsForDay: List<TaskCompletionForRoom> = emptyList(),
    val assignees: List<TaskAssigneeForRoom> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class RoomTasksViewModel(
    private val loadTasksForRoomByDateUseCase: LoadTasksForRoomByDateUseCase,
    private val loadTaskCompletionsForRoomUseCase: LoadTaskCompletionsForRoomUseCase,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val webSocketsRepo: WebSocketsRepo
) : ViewModel() {

    val websocketState = webSocketsRepo.websocketState

    private val _currentRoomId = MutableStateFlow("")
    val currentRoomId = _currentRoomId.asStateFlow()

    private val _selectedDate = MutableStateFlow(System.currentTimeMillis())
    val selectedDate = _selectedDate.asStateFlow()

    private val _weekTimeline = MutableStateFlow(timeHelper.getCurrentWeekTimeline())
    val weekTimeline = _weekTimeline.asStateFlow()

    fun setRoomId(roomId: String) {
        _currentRoomId.value = roomId
    }

    fun selectDate(millis: Long) {
        _selectedDate.value = millis
    }

    private val tasksForSelectedDay = combine(_currentRoomId, _selectedDate) { roomId, date ->
        roomId to date
    }.flatMapLatest { (roomId, date) ->
        if (roomId.isBlank()) flowOf(emptyList())
        else loadTasksForRoomByDateUseCase.execute(roomId, date)
    }

    private val completionsForSelectedDay = combine(_currentRoomId, _selectedDate) { roomId, date ->
        roomId to date
    }.flatMapLatest { (roomId, date) ->
        if (roomId.isBlank()) flowOf(emptyList())
        else loadTaskCompletionsForRoomUseCase.executeOfDate(roomId, date)
    }

    val uiState: StateFlow<RoomTasksUiState> = combine(
        _currentRoomId,
        _selectedDate,
        _weekTimeline,
        tasksForSelectedDay,
        completionsForSelectedDay
    ) { roomId, selectedDate, timeline, tasks, completions ->
        RoomTasksUiState(
            roomId = roomId,
            weekTimeline = timeline,
            selectedDayMillis = selectedDate,
            tasksForDay = tasks,
            completionsForDay = completions
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        RoomTasksUiState()
    )
}
