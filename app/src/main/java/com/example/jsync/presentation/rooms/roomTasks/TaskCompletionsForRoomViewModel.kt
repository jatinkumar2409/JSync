package com.example.jsync.presentation.rooms.roomTasks

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.data.models.TaskForRoomDTO
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.domain.tasksForRoom.usecases.AddTaskCompletionForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskCompletionForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RetryTaskCompletionForRoomUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.util.UUID

class TaskCompletionsForRoomViewModel(
    private val addTaskCompletionForRoomUseCase: AddTaskCompletionForRoomUseCase,
    private val deleteTaskCompletionForRoomUseCase: DeleteTaskCompletionForRoomUseCase,
    private val retryTaskCompletionForRoomUseCase: RetryTaskCompletionForRoomUseCase
) : ViewModel() {

    private val _errorFlow = MutableSharedFlow<String>()
    val errorFlow: SharedFlow<String> = _errorFlow.asSharedFlow()

    fun addTaskCompletionForRoom(taskForRoomDTO: TaskForRoomDTO, userId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val completionId = UUID.randomUUID().toString()
                val completion = TaskCompletionForRoom(
                    id = completionId,
                    taskRoomId = taskForRoomDTO.taskRoomId,
                    taskForRoomId = taskForRoomDTO.id,
                    completedBy = userId,
                    completionDate = taskForRoomDTO.belongsToDate,
                    version = 1L,
                    isDeleted = false,
                    syncState = SYNC_STATE.TO_BE_CREATED
                )
                addTaskCompletionForRoomUseCase.execute(completion)
            } catch (e: Exception) {
                Log.e("TaskCompForRoomVM", "Error adding task completion: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to add task completion for room")
            }
        }
    }

    fun deleteTaskCompletionForRoom(completion: TaskCompletionForRoom) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                deleteTaskCompletionForRoomUseCase.execute(completion)
            } catch (e: Exception) {
                Log.e("TaskCompForRoomVM", "Error deleting task completion: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to delete task completion for room")
            }
        }
    }

    fun retryTaskCompletionForRoom(completion: TaskCompletionForRoom) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                retryTaskCompletionForRoomUseCase.execute(completion)
            } catch (e: Exception) {
                Log.e("TaskCompForRoomVM", "Error retrying completion: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Completion retry failed for room")
            }
        }
    }
}
