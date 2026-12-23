package com.example.jsync.core.model.MainModel

import com.example.jsync.data.models.ModelState
import kotlinx.coroutines.flow.StateFlow

interface ModelManager {
    val modelState: StateFlow<ModelState>
    suspend fun initialize() : Result<Unit>
    suspend fun processMessage(
        userMessage: String,
        onToken: (String) -> Unit
    ): Result<String>
    fun resetConversation()
    fun close()
}
