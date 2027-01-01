package com.example.jsync.presentation.agent

import androidx.lifecycle.ViewModel
import com.example.jsync.core.helpers.AgentService
import com.example.jsync.core.helpers.AgentSource
import com.example.jsync.data.models.ModelState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

typealias ChatMessage = com.example.jsync.core.helpers.ChatMessage
typealias MessageSender = com.example.jsync.core.helpers.MessageSender

class AgentConversationViewModel(
    private val agentService: AgentService
) : ViewModel() {

    val modelState: StateFlow<ModelState> = agentService.modelState
    val currentSource: StateFlow<AgentSource?> = agentService.currentSource
    val messages: StateFlow<List<ChatMessage>> = agentService.messages

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    fun setSource(source: AgentSource, roomId: String? = null) {
        agentService.setSource(source, roomId)
    }

    fun clearSource() {
//        agentService.clear()
//        _inputText.value = ""
    }

    fun onInputTextChanged(newText: String) {
        _inputText.value = newText
    }

    fun sendMessage() {
        val prompt = _inputText.value.trim()
        if (prompt.isBlank()) return

        val currentState = modelState.value
        if (currentState is ModelState.Processing || currentState is ModelState.Initializing) {
            return
        }

        _inputText.value = ""
        agentService.sendMessage(prompt)
    }

    fun clearChat() {
        agentService.clearMessages()
    }

    fun retryInitialization() {
        agentService.retryInitialization()
    }
}
