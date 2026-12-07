package com.example.jsync.presentation.personalTasks

import android.util.Log
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.toTaskEntity
import com.example.jsync.data.models.TaskDTO
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.domain.tasks.usecases.AddTaskUseCase
import com.example.jsync.domain.tasks.usecases.DeleteTaskUseCase
import com.example.jsync.domain.tasks.usecases.LoadAllTasksUseCase
import com.example.jsync.domain.tasks.usecases.LoadTasksServerUseCase
import com.example.jsync.domain.tasks.usecases.ObserveWebSocketStateUseCase
import com.example.jsync.domain.tasks.usecases.RetryTaskUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class TasksViewModel(
    private val networkObserver: NetworkObserver,
    private val addTaskUseCase: AddTaskUseCase,
    private val deleteTaskUseCase: DeleteTaskUseCase,
    private val loadAllTasksUseCase: LoadAllTasksUseCase,
    private val loadTasksServerUseCase: LoadTasksServerUseCase,
    private val retryTaskUseCase: RetryTaskUseCase,
    observeWebSocketStateUseCase: ObserveWebSocketStateUseCase
) : ViewModel() {
    val isLoading = mutableStateOf(false)

    private val _errorFlow = MutableSharedFlow<String>()
    val errorFlow: SharedFlow<String> = _errorFlow.asSharedFlow()

    val websocketState = observeWebSocketStateUseCase.execute()

    init {
        getAllTasks()
    }

    fun getAllTasks() {
        viewModelScope.launch(Dispatchers.IO) {
            loadAllTasksUseCase.execute().collect { tasks ->
                Log.d("tasksTag", "All tasks are $tasks")
            }
        }
    }

    fun loadTasksWithNetworkStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            networkObserver.observeNetwork().collect { it ->
                if (it) {
                    loadTasks()
                }
            }
        }
    }

    fun loadTasks() {
        viewModelScope.launch(Dispatchers.IO) {
            isLoading.value = true
            loadTasksServerUseCase.execute { err ->
                viewModelScope.launch { _errorFlow.emit(err) }
            }
            isLoading.value = false
        }
    }

    fun addTask(taskDTO: TaskDTO, selectedDate: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                addTaskUseCase.execute(
                    taskDTO.toTaskEntity(
                        SYNC_STATE.TO_BE_CREATED
                    ).copy(
                        belongsToDate = selectedDate
                    )
                )
            } catch (e: Exception) {
                Log.d("websocket", "error is ${e.message}")
                _errorFlow.emit(e.message ?: "Failed to add task")
            }
        }
    }

    fun deleteTask(taskDTO: TaskDTO) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                deleteTaskUseCase.execute(
                    taskDTO.toTaskEntity(syncState = SYNC_STATE.TO_BE_DELETED)
                )
            } catch (e: Exception) {
                Log.d("websocket", "error is ${e.message}")
                _errorFlow.emit(e.message ?: "Failed to delete task")
            }
        }
    }

    fun retryTask(task: TaskEntity, taskCompletion: TaskCompletion? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                retryTaskUseCase.execute(task, taskCompletion)
            } catch (e: Exception) {
                Log.e("TasksViewModel", "Retry task error: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Task retry failed")
            }
        }
    }
}
