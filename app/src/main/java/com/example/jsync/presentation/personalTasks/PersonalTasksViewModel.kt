package com.example.jsync.presentation.personalTasks

import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.helpers.toTaskCompletion
import com.example.jsync.core.helpers.toTaskDto
import com.example.jsync.core.helpers.toTaskEntity
import com.example.jsync.core.helpers.toTaskForUi
import com.example.jsync.data.models.*
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.domain.tasks.repos.MainRepository
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo
import com.example.jsync.domain.tasks.usecases.GetTasksOfDateUseCase
import com.example.jsync.domain.tasks.usecases.LoadTaskCompletionsServerUseCase
import com.example.jsync.domain.tasks.usecases.LoadTaskCompletionsUseCase
import com.example.jsync.domain.tasks.usecases.UpdateTaskUseCase
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PersonalTasksViewModel(
    private val networkObserver: NetworkObserver,
    val prefDatastore: prefDatastore,
    private val webSocketsRepo: WebSocketsRepo,
    private val taskCompletionRepo: TaskCompletionRepo,
    private val mainRepo: MainRepository,
    private val updateTaskUseCase: UpdateTaskUseCase,
    private val getTasksOfDateUseCase: GetTasksOfDateUseCase,
    private val loadTaskCompletionsServerUseCase: LoadTaskCompletionsServerUseCase,
    private val loadTaskCompletionsUseCase: LoadTaskCompletionsUseCase,
    private val loadRoomsFromServerUseCase: com.example.jsync.domain.rooms.usecases.LoadRoomsFromServerUseCase
) : ViewModel() {
    private val _networkStatus = MutableStateFlow(false)
    val networkStatus = _networkStatus.asStateFlow()
    val websocketState = webSocketsRepo.websocketState

    private val selectedDate_ = MutableStateFlow(System.currentTimeMillis())
    val selectedDate = selectedDate_.asStateFlow()

    val taskCompletions = combine(
        selectedDate, prefDatastore.userId.filterNotNull()
    ) { date, userId ->
        date to userId
    }.flatMapLatest { (date, userId) ->
        loadTaskCompletionsUseCase.executeOfDate(date, userId)
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )

    val tasksFromRoom = prefDatastore.userId.filter { !(it.isNullOrEmpty() || it.trim().isEmpty()) }
        .flatMapLatest { userId ->
            mainRepo.getDisplayableTasks(userId!!)
        }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )

    val tasks = prefDatastore.userId
        .filter { !(it.isNullOrEmpty() || it.trim().isEmpty()) }
        .flatMapLatest { userId ->
            mainRepo.getDisplayableTasks(userId!!).map { list -> list.map { it.toTaskForUi() } }
        }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )

    val tags = mutableStateListOf("Undone")
    val selectedTags = mutableStateListOf<String>()

    private val _errorFlow = MutableSharedFlow<String>()
    val errorFlow: SharedFlow<String> = _errorFlow.asSharedFlow()

    val tasksOfDate = combine(
        selectedDate, prefDatastore.userId.filterNotNull()
    ) { date, userId ->
        date to userId
    }.flatMapLatest { (date, userId) ->
        val tasksFlow = getTasksOfDateUseCase.execute(belongsToDate = date, userId = userId)
        val taskCompletionsFlow = loadTaskCompletionsUseCase.executeOfDate(date, userId)
        combine(tasksFlow, taskCompletionsFlow) { tasks, taskCompletions ->
            tasks.map { task ->
                val taskCompletion = taskCompletions.firstOrNull { it.taskId == task.id }
                task.toTaskForUi().copy(
                    hasDone = if (task.type == 2) task.id in taskCompletions
                        .map { it.taskId } else task.hasDone,
                    syncState = if (taskCompletion == null) task.syncState else {
                        if (taskCompletion.syncState == SYNC_STATE.TO_BE_DELETED) SYNC_STATE.TO_DELETE_TASK_COMPLETION
                        else if (taskCompletion.syncState == SYNC_STATE.TO_BE_CREATED) SYNC_STATE.TO_ADD_TASK_COMPLETION
                        else SYNC_STATE.SYNCED
                    }
                )
            }
        }
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    init {
        observeNetwork()
        connectToWebSocket()
        getNewTasks()
    }

    fun updateSelectedDate(date: Long) {
        selectedDate_.value = date
    }

    fun loadTasksCompletionsOfDate() {
        viewModelScope.launch {
            try {
                val toBeDeleted = prefDatastore.getToBeDeletedTaskCompletions().first()
                val date = selectedDate_.value
                loadTaskCompletionsServerUseCase.executeOfDate(date, toBeDeleted) { err ->
                    viewModelScope.launch { _errorFlow.emit(err) }
                }
            } catch (e: Exception) {
                _errorFlow.emit(e.message.toString())
            }
        }
    }

    fun upsertTaskLocally(task: TaskEntity) {
        viewModelScope.launch {
            mainRepo.upsertSyncedTask(task)
        }
    }

    fun deleteTaskLocally(task: TaskEntity) {
        viewModelScope.launch {
            mainRepo.deleteSyncedTask(task)
        }
    }

    fun observeNetwork() {
        viewModelScope.launch(Dispatchers.IO) {
            networkObserver.observeNetwork().collect { it ->
                _networkStatus.value = it
            }
        }
    }

    fun connectToWebSocket() {
        viewModelScope.launch {
            val userId = prefDatastore.userId.firstOrNull() ?: return@launch
            webSocketsRepo.connect(
                userId = userId,
                onError = { err ->
                    viewModelScope.launch { _errorFlow.emit(err) }
                }
            )
        }
    }

    fun getNewTasks() {
        viewModelScope.launch(Dispatchers.IO) {
            webSocketsRepo.messages.collect { message ->
                Log.d("WebsocketSync", "MainViewModel received WebSocket message: $message")
                when (message) {
                    is TaskMessage -> {
                        val task = message.task
                        Log.i("WebsocketSync", "Received task from WS -> ID: ${task.id}, Name: '${task.taskName}', UserId: '${task.userId}', BelongsToDate: ${task.belongsToDate} (${timeHelper.formatDate(task.belongsToDate)}), Version: ${task.version}")
                        mainRepo.upsertSyncedTask(task.toTaskEntity())
                        Log.d("WebsocketSync", "Upserted synced task ${task.id} into Room DB")
                        val _tags = task.tags.split(",")
                        tags.forEach { it ->
                            if (it !in tags) tags.add(it)
                        }
                    }
                    is UpdateTaskMessage -> {
                        val task = message.task
                        Log.i("WebsocketSync", "Received update_task from WS -> ID: ${task.id}, Name: '${task.taskName}', Version: ${task.version}")
                        mainRepo.upsertSyncedTask(task.toTaskEntity())
                        Log.d("WebsocketSync", "Upserted synced updated task ${task.id} into Room DB")
                    }
                    is DeleteTaskMessage -> {
                        Log.i("WebsocketSync", "Received delete_task from WS -> ID: ${message.task.id}")
                        mainRepo.deleteSyncedTask(message.task.toTaskEntity())
                    }
                    is TaskCompletionMessage -> {
                        val taskCompletion = message.taskCompletion
                        Log.i("WebsocketSync", "Received task_completion from WS -> ID: ${taskCompletion.id}")
                        taskCompletionRepo.upsertSyncedTaskCompletion(
                            taskCompletion.toTaskCompletion(SYNC_STATE.SYNCED)
                        )
                    }
                    is DeleteTaskCompletionMessage -> {
                        val taskCompletion = message.taskCompletion
                        Log.i("WebsocketSync", "Received delete_task_completion from WS -> ID: ${taskCompletion.id}")
                        taskCompletionRepo.deleteSyncedTaskCompletion(taskCompletion.toTaskCompletion())
                    }
                    is ErrorForTaskMessage -> {
                        message.error?.let { err ->
                            if (!err.lowercase().contains("stale")) viewModelScope.launch { _errorFlow.emit(err) }
                        }
                        message.task?.let { mainRepo.upsertSyncedTask(it.toTaskEntity(SYNC_STATE.TO_BE_CREATED)) }
                    }
                    is ErrorForUpdateTaskMessage -> {
                        message.error?.let { err ->
                            if (!err.lowercase().contains("stale")) viewModelScope.launch { _errorFlow.emit(err) }
                        }
                        message.task?.let { mainRepo.upsertSyncedTask(it.toTaskEntity(SYNC_STATE.TO_BE_UPDATED)) }
                    }
                    is ErrorForDeleteTaskMessage -> {
                        message.error?.let { err ->
                            if (!err.lowercase().contains("stale")) viewModelScope.launch { _errorFlow.emit(err) }
                        }
                        message.task?.let { mainRepo.upsertSyncedTask(it.toTaskEntity(SYNC_STATE.TO_BE_DELETED)) }
                    }
                    is ErrorMessage -> {
                        viewModelScope.launch { _errorFlow.emit(message.error) }
                    }
                    is AddTaskForRoomMessage -> {
                        mainRepo.upsertSyncedTask(message.task.toTaskEntity())
                    }
                    is UpdateTaskForRoomMessage -> {
                        mainRepo.upsertSyncedTask(message.task.toTaskEntity())
                    }
                    is AddMemberToRoomMessage, is RemoveMemberFromRoomMessage, is UpdateRoomMessage,
                    is DeleteTaskForRoomMessage, is AddTaskCompletionForRoomMessage, is DeleteTaskCompletionForRoomMessage,
                    is AssignTaskMessage, is UnassignTaskMessage, is JoinMemberMessage, is RemoveMemberMessage -> {
                        Log.d("WebsocketSync", "Room event received: $message")
                    }
                    is PingMessage, PongMessage, is ErrorForTaskCompletionMessage -> {}
                }
            }
        }
    }

    fun updateTask(taskDTO: TaskDTO) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val updatedTask = updateTaskUseCase.execute(taskDTO.toTaskEntity(syncState = SYNC_STATE.TO_BE_UPDATED))
                Log.d("tag1444444", "Updated task is ${updatedTask.toTaskDto()}")
            } catch (e: Exception) {
                Log.d("tag1", e.message.toString())
                _errorFlow.emit(e.message ?: "Failed to update task")
            }
        }
    }

    fun addTag(tag: String) {
        if (tag !in tags) {
            tags.add(tag)
        }
    }
}
