package com.example.jsync.core.model.MainModel

import android.content.Context
import android.util.Log
import com.example.jsync.core.helpers.AgentContextHolder
import com.example.jsync.core.helpers.FirebaseHelper
import com.example.jsync.core.helpers.ModelDownloader
import com.example.jsync.data.models.ModelState
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.LogSeverity
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.tool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@OptIn(ExperimentalApi::class)
class ModelManagerImpl(
    private val context: Context,
    private val modelDownloader: ModelDownloader,
    private val agentContextHolder: AgentContextHolder
) : ModelManager {

    companion object {
        private const val TAG = "ModelManagerImpl"
    }

    private val _modelState = MutableStateFlow<ModelState>(ModelState.Idle)
    override val modelState: StateFlow<ModelState> = _modelState.asStateFlow()

    private var engine: Engine? = null
    private var conversation: Conversation? = null

    init {
        try {
            Engine.setNativeMinLogSeverity(LogSeverity.VERBOSE)
            ExperimentalFlags.convertCamelToSnakeCaseInToolDescription = false
            Log.d(TAG, "LiteRT native log severity set to VERBOSE; convertCamelToSnakeCaseInToolDescription=false")
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to configure LiteRT flags/log severity", e)
        }
    }

    override suspend fun initialize(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val source = agentContextHolder.currentSource.value
                ?: return@withContext Result.failure(
                    IllegalStateException("Agent source is null. Cannot initialize model without an active source.")
                )
            val systemPrompt = agentContextHolder.currentSystemPrompt.value
            if (systemPrompt.isNullOrBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("System prompt is null or blank for source=$source.")
                )
            }
            val toolSets = agentContextHolder.currentToolSets.value
            if (toolSets.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Available tool sets are empty for source=$source.")
                )
            }

            if (engine == null) {
                Log.i(TAG, "Starting LiteRT Model Engine initialization...")
                _modelState.value = ModelState.Initializing

                val modelFile = modelDownloader.getModelFile()
                Log.d(TAG, "Model file path: ${modelFile.absolutePath}, exists: ${modelFile.exists()}, length: ${modelFile.length()} bytes")

                require(modelFile.exists() && modelFile.length() > 0L) {
                    "Model file not found or empty: ${modelFile.absolutePath}"
                }

                val cacheDir = context.cacheDir.absolutePath
                val engineConfig = EngineConfig(
                    modelPath = modelFile.absolutePath,
                    cacheDir = cacheDir,
                    backend = Backend.CPU()
                )

                Log.i(TAG, "Creating Engine instance with Backend.CPU()...")
                val newEngine = Engine(engineConfig)
                newEngine.initialize()
                engine = newEngine
                Log.i(TAG, "Engine initialized successfully!")
            } else {
                Log.d(TAG, "Reusing cached Engine; creating fresh Conversation for source=$source.")
            }

            val activeEngine = engine ?: throw IllegalStateException("Engine is not initialized.")

            conversation?.close()
            conversation = null

            val toolProviders = toolSets.map { tool(it) }
            val conversationConfig = ConversationConfig(
                systemInstruction = Contents.of(systemPrompt),
                tools = toolProviders,
                automaticToolCalling = true
            )
            conversation = activeEngine.createConversation(conversationConfig)

            _modelState.value = ModelState.Ready
            Log.i(TAG, "ModelManager initialization COMPLETE for source=$source.")

            Result.success(Unit)
        } catch (e: Throwable) {
            Log.e(TAG, "Model initialization FAILED with ${e.javaClass.name}: ${e.message}", e)
            FirebaseHelper.recordNonFatal(e, "Model initialization failed")
            _modelState.value = ModelState.Error(
                message = e.localizedMessage ?: "Model initialization failed (${e.javaClass.simpleName})",
                cause = e
            )
            Result.failure(e)
        }
    }

    override suspend fun processMessage(
        userMessage: String,
        onToken: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val source = agentContextHolder.currentSource.value
                ?: throw IllegalStateException("Agent source is null. Cannot process message without an active source.")
            val systemPrompt = agentContextHolder.currentSystemPrompt.value
            require(!systemPrompt.isNullOrBlank()) {
                "System prompt is null or blank for source=$source."
            }
            val toolSets = agentContextHolder.currentToolSets.value
            require(toolSets.isNotEmpty()) {
                "Available tool sets are empty for source=$source."
            }

            if (conversation == null || engine == null) {
                Log.w(TAG, "Engine or Conversation missing for source=$source. Initializing...")
                val initResult = initialize()
                if (initResult.isFailure) {
                    val ex = initResult.exceptionOrNull() ?: IllegalStateException("Engine initialization failed.")
                    Log.e(TAG, "Auto-initialization failed during processMessage", ex)
                    throw ex
                }
            }

            if (agentContextHolder.currentSource.value == null) {
                throw IllegalStateException("Agent source became null. Aborting message processing.")
            }

            val conv = conversation ?: throw IllegalStateException("Conversation is null after initialization")

            _modelState.value = ModelState.Processing("")
            val responseBuilder = StringBuilder()

            Log.d(TAG, "Processing prompt for source=$source: '$userMessage'")

            suspendCancellableCoroutine { continuation ->
                conv.sendMessageAsync(
                    userMessage,
                    object : MessageCallback {
                        override fun onMessage(message: Message) {
                            if (message.toolCalls.isNotEmpty()) {
                                message.toolCalls.forEach { tc ->
                                    Log.i(TAG, "LLM Selected ToolCall -> Name: '${tc.name}', Arguments: ${tc.arguments}")
                                }
                            }

                            val part = message.contents.contents
                                .filterIsInstance<com.google.ai.edge.litertlm.Content.Text>()
                                .joinToString("") { it.text }

                            if (part.isNotEmpty()) {
                                responseBuilder.append(part)
                                val currentText = responseBuilder.toString()
                                _modelState.value = ModelState.Processing(currentText)
                                onToken(part)
                            }
                        }

                        override fun onDone() {
                            val fullResponse = responseBuilder.toString()
                            Log.i(TAG, "Message generation done. Response length: ${fullResponse.length}")
                            _modelState.value = ModelState.Ready
                            if (continuation.isActive) {
                                continuation.resume(fullResponse)
                            }
                        }

                        override fun onError(throwable: Throwable) {
                            Log.e(TAG, "Error during message generation", throwable)
                            _modelState.value = ModelState.Error(
                                message = throwable.localizedMessage ?: "Generation error",
                                cause = throwable
                            )
                            if (continuation.isActive) {
                                continuation.resumeWithException(throwable)
                            }
                        }
                    }
                )
            }
        }
    }

    override fun resetConversation() {
        try {
            Log.i(TAG, "Closing active Conversation (keeping Engine cached)...")
            conversation?.close()
        } catch (e: Throwable) {
            Log.w(TAG, "Error closing conversation: ${e.message}")
        } finally {
            conversation = null
            if (_modelState.value !is ModelState.Error) {
                _modelState.value = ModelState.Idle
            }
        }
    }

    override fun close() {
        try {
            Log.i(TAG, "Closing Conversation and Engine...")
            conversation?.close()
            conversation = null
            engine?.close()
            engine = null
            _modelState.value = ModelState.Idle
        } catch (e: Throwable) {
            Log.e(TAG, "Error closing engine: ${e.localizedMessage}", e)
            _modelState.value = ModelState.Error("Error closing engine: ${e.localizedMessage}", e)
        }
    }
}
