package com.example.jsync.core.model.MainModel

import com.example.jsync.core.helpers.AgentSource
import com.example.jsync.data.models.ModelState
import com.google.ai.edge.litertlm.ToolSet
import kotlinx.coroutines.flow.StateFlow

interface ModelManager {
    val modelState: StateFlow<ModelState>
    val source: AgentSource?
    val roomId: String?
    suspend fun initialize(
        source: AgentSource,
        roomId: String?,
        systemPrompt: String,
        toolSets: List<ToolSet>,
    ): Result<Unit>
    suspend fun processMessage(
        source: AgentSource,
        roomId: String?,
        systemPrompt: String,
        toolSets: List<ToolSet>,
        userMessage: String,
        onToken: (String) -> Unit,
    ): Result<String>
    fun resetConversation()
    fun close()
}
