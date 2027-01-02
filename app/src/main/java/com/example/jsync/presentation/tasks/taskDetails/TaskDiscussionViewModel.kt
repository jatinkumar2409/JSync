package com.example.jsync.presentation.tasks.taskDetails

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.entities.RoomUser
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomDiscussionMessageRepository
import com.example.jsync.domain.tasksForRoom.usecases.AddTaskForRoomDiscussionMessageUseCase
import com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskForRoomDiscussionMessageUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RetryTaskDiscussionMessageForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.UpdateTaskForRoomDiscussionMessageUseCase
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
import java.util.UUID

data class DiscussionMessageUiModel(
    val message: TaskForRoomDiscussionMessage,
    val senderUser: RoomUser? = null,
    val isCurrentUser: Boolean = false
)

data class TaskDiscussionUiState(
    val taskForRoomId: String = "",
    val currentUserId: String = "",
    val messages: List<DiscussionMessageUiModel> = emptyList(),
    val inputText: String = "",
    val editingMessage: TaskForRoomDiscussionMessage? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class TaskDiscussionViewModel(
    private val taskForRoomDiscussionMessageDao: TaskForRoomDiscussionMessageDao,
    private val roomUserDao: RoomUserDao,
    private val addTaskForRoomDiscussionMessageUseCase: AddTaskForRoomDiscussionMessageUseCase,
    private val updateTaskForRoomDiscussionMessageUseCase: UpdateTaskForRoomDiscussionMessageUseCase,
    private val deleteTaskForRoomDiscussionMessageUseCase: DeleteTaskForRoomDiscussionMessageUseCase,
    private val retryTaskDiscussionMessageForRoomUseCase: RetryTaskDiscussionMessageForRoomUseCase,
    private val discussionMessageRepository: TaskForRoomDiscussionMessageRepository,
    private val prefDatastore: prefDatastore
) : ViewModel() {

    private val _taskForRoomId = MutableStateFlow("")
    val taskForRoomId = _taskForRoomId.asStateFlow()

    private val _currentUserId = MutableStateFlow("")
    val currentUserId = _currentUserId.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText = _inputText.asStateFlow()

    private val _editingMessage = MutableStateFlow<TaskForRoomDiscussionMessage?>(null)
    val editingMessage = _editingMessage.asStateFlow()

    private val _errorFlow = MutableSharedFlow<String>()
    val errorFlow: SharedFlow<String> = _errorFlow.asSharedFlow()

    private val _messageFlow = MutableSharedFlow<String>()
    val messageFlow: SharedFlow<String> = _messageFlow.asSharedFlow()

    private val rawMessages = _taskForRoomId.flatMapLatest { taskId ->
        if (taskId.isBlank()) flowOf(emptyList())
        else taskForRoomDiscussionMessageDao.getMessagesForTask(taskId)
    }

    val uiState: StateFlow<TaskDiscussionUiState> = combine(
        _taskForRoomId,
        _currentUserId,
        _inputText,
        _editingMessage,
        rawMessages
    ) { taskId, currentUserId, inputText, editingMessage, messagesList ->
        val senderIds = messagesList.map { it.memberId }.distinct()
        val usersList = if (senderIds.isNotEmpty()) roomUserDao.getUsersByIdsList(senderIds) else emptyList()
        val userMap = usersList.associateBy { it.userId }

        val uiModels = messagesList.map { msg ->
            DiscussionMessageUiModel(
                message = msg,
                senderUser = userMap[msg.memberId],
                isCurrentUser = msg.memberId == currentUserId
            )
        }

        TaskDiscussionUiState(
            taskForRoomId = taskId,
            currentUserId = currentUserId,
            messages = uiModels,
            inputText = inputText,
            editingMessage = editingMessage
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        TaskDiscussionUiState()
    )

    fun initialize(taskId: String) {
        if (taskId.isBlank()) return
        _taskForRoomId.value = taskId
        viewModelScope.launch(Dispatchers.IO) {
            val userId = prefDatastore.userId.first() ?: ""
            _currentUserId.value = userId
            taskForRoomDiscussionMessageDao.markMessagesAsReadForTask(taskId)
        }
    }

    fun updateInputText(text: String) {
        _inputText.value = text
    }

    fun startEditingMessage(message: TaskForRoomDiscussionMessage) {
        _editingMessage.value = message
        _inputText.value = message.message
    }

    fun cancelEditing() {
        _editingMessage.value = null
        _inputText.value = ""
    }

    fun sendMessage() {
        val text = _inputText.value.trim()
        val taskId = _taskForRoomId.value
        val userId = _currentUserId.value
        if (text.isBlank() || taskId.isBlank()) return

        val currentEditing = _editingMessage.value

        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (currentEditing != null) {
                    val updatedMsg = currentEditing.copy(message = text)
                    updateTaskForRoomDiscussionMessageUseCase.execute(updatedMsg)
                    _editingMessage.value = null
                } else {
                    val newMsg = TaskForRoomDiscussionMessage(
                        id = UUID.randomUUID().toString(),
                        taskForRoomId = taskId,
                        memberId = userId,
                        message = text,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                        syncState = SYNC_STATE.TO_BE_CREATED,
                        hasRead = true
                    )
                    addTaskForRoomDiscussionMessageUseCase.execute(newMsg)
                }
                _inputText.value = ""
            } catch (e: Exception) {
                Log.e("TaskDiscussionVM", "Error sending/updating discussion message: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to process message")
            }
        }
    }

    fun deleteDiscussionMessage(message: TaskForRoomDiscussionMessage) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                deleteTaskForRoomDiscussionMessageUseCase.execute(message)
            } catch (e: Exception) {
                Log.e("TaskDiscussionVM", "Error deleting discussion message: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Failed to delete message")
            }
        }
    }

    fun retryDiscussionMessage(message: TaskForRoomDiscussionMessage) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                retryTaskDiscussionMessageForRoomUseCase.execute(message)
            } catch (e: Exception) {
                Log.e("TaskDiscussionVM", "Error retrying message sync: ${e.message}", e)
                _errorFlow.emit(e.message ?: "Message sync failed")
            }
        }
    }

    fun reportDiscussionMessage(message: TaskForRoomDiscussionMessage) {
        viewModelScope.launch(Dispatchers.IO) {
            discussionMessageRepository.reportDiscussionMessage(message.id).fold(
                onSuccess = {
                    _messageFlow.emit("Message reported")
                },
                onFailure = { error ->
                    Log.e("TaskDiscussionVM", "Error reporting discussion message: ${error.message}", error)
                    _errorFlow.emit(error.message ?: "Failed to report message")
                }
            )
        }
    }
}
