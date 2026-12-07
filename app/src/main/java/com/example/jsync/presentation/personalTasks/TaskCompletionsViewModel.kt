package com.example.jsync.presentation.personalTasks

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.toTaskCompletion
import com.example.jsync.data.models.TaskCompletionDTO
import com.example.jsync.data.models.TaskDTO
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.domain.tasks.usecases.AddTaskCompletionUseCase
import com.example.jsync.domain.tasks.usecases.DeleteTaskCompletionUseCase
import com.example.jsync.domain.tasks.usecases.LoadTaskCompletionsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.util.UUID

class TaskCompletionsViewModel(
    private val addTaskCompletionUseCase: AddTaskCompletionUseCase,
    private val deleteTaskCompletionUseCase: DeleteTaskCompletionUseCase,
    private val loadTaskCompletionsUseCase: LoadTaskCompletionsUseCase
) : ViewModel() {

    private val _errorFlow = MutableSharedFlow<String>()
    val errorFlow: SharedFlow<String> = _errorFlow.asSharedFlow()

    init {
        getAllTaskCompletions()
    }

    fun getAllTaskCompletions() {
        viewModelScope.launch(Dispatchers.IO) {
            loadTaskCompletionsUseCase.executeAll().collect { taskCompletions ->
                Log.d("tasksTag", "All task completions are $taskCompletions")
            }
        }
    }

    fun addTaskCompletion(taskDTO: TaskDTO) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val taskCompletionId = UUID.randomUUID().toString()
                val taskCompletionDto = TaskCompletionDTO(
                    id = taskCompletionId,
                    taskId = taskDTO.id,
                    completionDate = taskDTO.belongsToDate,
                    isDeleted = false
                )
                addTaskCompletionUseCase.execute(
                    taskCompletionDto.toTaskCompletion(
                        syncState = SYNC_STATE.TO_BE_CREATED
                    )
                )
            } catch (e: Exception) {
                _errorFlow.emit(e.message ?: "Failed to add task completion")
            }
        }
    }

    fun deleteTaskCompletion(taskCompletion: TaskCompletion) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                deleteTaskCompletionUseCase.execute(taskCompletion)
            } catch (e: Exception) {
                _errorFlow.emit(e.message ?: "Failed to delete task completion")
            }
        }
    }
}
