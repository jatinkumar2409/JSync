package com.example.jsync.presentation.rooms.roomTasks

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.toTaskAssigneeForRoom
import com.example.jsync.core.helpers.toTaskForRoom
import com.example.jsync.data.models.TaskForRoomAssigneeDTO
import com.example.jsync.data.models.TaskForRoomDTO
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.domain.tasks.usecases.ObserveWebSocketStateUseCase
import com.example.jsync.domain.tasksForRoom.usecases.AddTaskForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.AssignUserToTaskUseCase
import com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RemoveTaskAssignmentUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RetryTaskForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.UpdateTaskForRoomUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class TasksForRoomViewModel(
    private val addTaskForRoomUseCase: AddTaskForRoomUseCase,
    private val updateTaskForRoomUseCase: UpdateTaskForRoomUseCase,
    private val deleteTaskForRoomUseCase: DeleteTaskForRoomUseCase,
    private val retryTaskForRoomUseCase: RetryTaskForRoomUseCase,
    private val assignUserToTaskUseCase: AssignUserToTaskUseCase,
    private val removeTaskAssignmentUseCase: RemoveTaskAssignmentUseCase,
    private val  observeWebSocketStateUseCase: ObserveWebSocketStateUseCase
) : ViewModel() {

    private val _errorFlow = MutableSharedFlow<String>()
    val errorFlow: SharedFlow<String> = _errorFlow.asSharedFlow()

    val websocketState = observeWebSocketStateUseCase.execute()

    fun addTaskForRoom(taskForRoomDTO: TaskForRoomDTO, selectedDate: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                addTaskForRoomUseCase.execute(
                    taskForRoomDTO.toTaskForRoom(
                        syncState = SYNC_STATE.TO_BE_CREATED
                    ).copy(
                        belongsToDate = selectedDate
                    )
                )
            } catch (e: Exception) {
                Log.e("TasksForRoomVM", "Failed to add task for room: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to add task for room")
            }
        }
    }

    fun updateTaskForRoom(taskForRoomDTO: TaskForRoomDTO) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                updateTaskForRoomUseCase.execute(
                    taskForRoomDTO.toTaskForRoom(syncState = SYNC_STATE.TO_BE_UPDATED)
                )
            } catch (e: Exception) {
                Log.e("TasksForRoomVM", "Failed to update task for room: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to update task for room")
            }
        }
    }

    fun deleteTaskForRoom(taskForRoomDTO: TaskForRoomDTO) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                deleteTaskForRoomUseCase.execute(
                    taskForRoomDTO.toTaskForRoom(syncState = SYNC_STATE.TO_BE_DELETED)
                )
            } catch (e: Exception) {
                Log.e("TasksForRoomVM", "Failed to delete task for room: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to delete task for room")
            }
        }
    }

    fun assignUserToTask(assignmentDTO: TaskForRoomAssigneeDTO) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                assignUserToTaskUseCase.execute(
                    assignmentDTO.toTaskAssigneeForRoom(syncState = SYNC_STATE.TO_BE_CREATED)
                )
            } catch (e: Exception) {
                Log.e("TasksForRoomVM", "Failed to assign user to task: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to assign user to task")
            }
        }
    }

    fun removeTaskAssignment(assignmentDTO: TaskForRoomAssigneeDTO) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                removeTaskAssignmentUseCase.execute(
                    assignmentDTO.toTaskAssigneeForRoom(syncState = SYNC_STATE.TO_BE_DELETED)
                )
            } catch (e: Exception) {
                Log.e("TasksForRoomVM", "Failed to remove task assignment: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to remove task assignment")
            }
        }
    }

    fun retryTaskForRoom(taskForRoom: TaskForRoom) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                retryTaskForRoomUseCase.execute(taskForRoom)
            } catch (e: Exception) {
                Log.e("TasksForRoomVM", "Retry task for room error: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Room task retry failed")
            }
        }
    }
}
