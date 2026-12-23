package com.example.jsync.presentation.agent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.AgentContextHolder
import com.example.jsync.core.helpers.AgentSource
import com.example.jsync.core.model.MainModel.ModelManager
import com.example.jsync.data.models.ModelState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false
)

enum class MessageSender {
    USER,
    AGENT
}

class AgentConversationViewModel(
    private val modelManager: ModelManager,
    private val agentContextHolder: AgentContextHolder
) : ViewModel() {

    val modelState: StateFlow<ModelState> = modelManager.modelState
    val currentSource: StateFlow<AgentSource?> = agentContextHolder.currentSource

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    fun setSource(source: AgentSource, roomId: String? = null) {
        val previousSource = agentContextHolder.currentSource.value
        val previousRoomId = agentContextHolder.currentRoomId.value
        if (previousSource != source || previousRoomId != roomId) {
            _messages.value = emptyList()
            viewModelScope.launch {
                agentContextHolder.setAgentSource(source, roomId)
                modelManager.initialize()
            }
        } else if (modelState.value is ModelState.Idle) {
            viewModelScope.launch {
                modelManager.initialize()
            }
        }
    }

    fun clearSource() {
        agentContextHolder.clear()
        modelManager.resetConversation()
    }

    fun onInputTextChanged(newText: String) {
        _inputText.value = newText
    }

    fun sendMessage() {
        if (agentContextHolder.currentSource.value == null) return

        val prompt = _inputText.value.trim()
        if (prompt.isBlank()) return

        val currentState = modelState.value
        if (currentState is ModelState.Processing || currentState is ModelState.Initializing) {
            return
        }

        val userMessage = ChatMessage(
            sender = MessageSender.USER,
            text = prompt
        )

        _inputText.value = ""

        val agentMessageId = UUID.randomUUID().toString()
        val agentMessage = ChatMessage(
            id = agentMessageId,
            sender = MessageSender.AGENT,
            text = "",
            isStreaming = true
        )

        _messages.value = _messages.value + userMessage + agentMessage

        viewModelScope.launch {
            val result = modelManager.processMessage(
                userMessage = prompt,
                onToken = { token ->
                    _messages.value = _messages.value.map { msg ->
                        if (msg.id == agentMessageId) {
                            msg.copy(text = msg.text + token)
                        } else {
                            msg
                        }
                    }
                }
            )

            _messages.value = _messages.value.map { msg ->
                if (msg.id == agentMessageId) {
                    val finalContent = if (result.isSuccess) {
                        msg.text.ifBlank { result.getOrDefault("") }
                    } else {
                        "Error: ${result.exceptionOrNull()?.localizedMessage ?: "Failed to generate response"}"
                    }
                    msg.copy(text = finalContent, isStreaming = false)
                } else {
                    msg
                }
            }
        }
    }

    fun clearChat() {
        _messages.value = emptyList()
    }

    fun retryInitialization() {
        if (agentContextHolder.currentSource.value == null) return
        viewModelScope.launch {
            modelManager.initialize()
        }
    }
}
