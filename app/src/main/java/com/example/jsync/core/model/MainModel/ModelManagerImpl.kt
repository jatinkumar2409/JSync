package com.example.jsync.core.model.MainModel

import android.content.Context
import android.util.Log
import com.example.jsync.core.helpers.AgentSource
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
import com.google.ai.edge.litertlm.ThinkingConfig
import com.google.ai.edge.litertlm.ToolSet
import com.google.ai.edge.litertlm.tool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@OptIn(ExperimentalApi::class, ExperimentalCoroutinesApi::class)
class ModelManagerImpl(
    private val context: Context,
    private val modelDownloader: ModelDownloader
) : ModelManager {

    companion object {
        private const val TAG = "ModelManagerImpl"
    }

    private val _modelState = MutableStateFlow<ModelState>(ModelState.Idle)
    override val modelState: StateFlow<ModelState> = _modelState.asStateFlow()

    private val modelLifecycleDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val cleanupScope = CoroutineScope(SupervisorJob() + modelLifecycleDispatcher)

    @Volatile
    private var engine: Engine? = null

    @Volatile
    private var conversation: Conversation? = null

    @Volatile
    override var source: AgentSource? = null
        private set

    @Volatile
    override var roomId: String? = null
        private set

    init {
        try {
            Engine.setNativeMinLogSeverity(LogSeverity.VERBOSE)
            ExperimentalFlags.convertCamelToSnakeCaseInToolDescription = false
            Log.d(TAG, "LiteRT native log severity set to VERBOSE; convertCamelToSnakeCaseInToolDescription=false")
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to configure LiteRT flags/log severity", e)
        }
    }

    override suspend fun initialize(
        source: AgentSource,
        roomId: String?,
        systemPrompt: String,
        toolSets: List<ToolSet>,
    ): Result<Unit> = withContext(modelLifecycleDispatcher) {
        try {
            currentCoroutineContext().ensureActive()
            if (systemPrompt.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("System prompt is blank for source=$source.")
                )
            }
            if (toolSets.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Available tool sets are empty for source=$source.")
                )
            }

            if (conversation != null && this@ModelManagerImpl.source == source && this@ModelManagerImpl.roomId == roomId) {
                Log.d(TAG, "Reusing existing Conversation for source=$source, roomId=$roomId.")
                _modelState.value = ModelState.Ready
                return@withContext Result.success(Unit)
            }

            _modelState.value = ModelState.Initializing

            if (engine == null) {
                Log.i(TAG, "Starting LiteRT Model Engine initialization...")

                val modelFile = modelDownloader.getModelFile()
                Log.d(TAG, "Model file path: ${modelFile.absolutePath}, exists: ${modelFile.exists()}, length: ${modelFile.length()} bytes")

                require(modelFile.exists() && modelFile.length() > 0L) {
                    "Model file not found or empty: ${modelFile.absolutePath}"
                }

                val cacheDir = context.cacheDir.absolutePath
                val engineConfig = EngineConfig(
                    modelPath = modelFile.absolutePath,
                    cacheDir = cacheDir,
                    backend = Backend.CPU(threadCount = 4)
                )

                Log.i(TAG, "Creating Engine instance with Backend.CPU(threadCount = 4)...")
                val newEngine = Engine(engineConfig)
                newEngine.initialize()
                engine = newEngine
                Log.i(TAG, "Engine initialized successfully!")
            } else {
                Log.d(TAG, "Reusing cached Engine; creating fresh Conversation for source=$source, roomId=$roomId.")
            }

            currentCoroutineContext().ensureActive()

            val activeEngine = engine ?: throw IllegalStateException("Engine is not initialized.")

            val previousConversation = conversation
            conversation = null
            this@ModelManagerImpl.source = null
            this@ModelManagerImpl.roomId = null
            previousConversation?.let {
                runCatching { it.close() }
                    .onFailure { e -> Log.w(TAG, "Error closing previous conversation: ${e.message}") }
            }

            val toolProviders = toolSets.map { tool(it) }
            val conversationConfig = ConversationConfig(
                systemInstruction = Contents.of(systemPrompt),
                tools = toolProviders,
                automaticToolCalling = true,
                prefillPrefaceOnInit = true,
                thinkingConfig = ThinkingConfig(enableThinking = false)
            )
            val newConversation = activeEngine.createConversation(conversationConfig)

            if (!coroutineContext.isActive) {
                runCatching { newConversation.close() }
                conversation = null
                this@ModelManagerImpl.source = null
                this@ModelManagerImpl.roomId = null
                _modelState.value = ModelState.Idle
                currentCoroutineContext().ensureActive()
            }

            conversation = newConversation
            this@ModelManagerImpl.source = source
            this@ModelManagerImpl.roomId = roomId
            _modelState.value = ModelState.Ready
            Log.i(TAG, "ModelManager initialization COMPLETE for source=$source, roomId=$roomId.")

            Result.success(Unit)
        } catch (e: CancellationException) {
            Log.i(TAG, "Model initialization cancelled cleanly")
            runCatching { conversation?.close() }
            conversation = null
            this@ModelManagerImpl.source = null
            this@ModelManagerImpl.roomId = null
            _modelState.value = ModelState.Idle
            throw e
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
        source: AgentSource,
        roomId: String?,
        systemPrompt: String,
        toolSets: List<ToolSet>,
        userMessage: String,
        onToken: (String) -> Unit,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(systemPrompt.isNotBlank()) {
                "System prompt is null or blank for source=$source."
            }
            require(toolSets.isNotEmpty()) {
                "Available tool sets are empty for source=$source."
            }

            if (conversation == null || engine == null) {
                Log.w(TAG, "Engine or Conversation missing for source=$source. Initializing...")
                val initResult = initialize(
                    source = source,
                    roomId = roomId,
                    systemPrompt = systemPrompt,
                    toolSets = toolSets
                )
                if (initResult.isFailure) {
                    val ex = initResult.exceptionOrNull() ?: IllegalStateException("Engine initialization failed.")
                    Log.e(TAG, "Auto-initialization failed during processMessage", ex)
                    throw ex
                }
            }

            currentCoroutineContext().ensureActive()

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
//        val convToClose = conversation
//        conversation = null
//        this@ModelManagerImpl.source = null
//        this@ModelManagerImpl.roomId = null
//        _modelState.value = ModelState.Idle
//
//        if (convToClose != null) {
//            cleanupScope.launch {
//                try {
//                    Log.i(TAG, "Closing active Conversation on IO (keeping Engine cached)...")
//                    convToClose.close()
//                } catch (e: Throwable) {
//                    Log.w(TAG, "Error closing conversation: ${e.message}")
//                }
//            }
//        }
    }

    override fun close() {
        val convToClose = conversation
        val engineToClose = engine
        conversation = null
        engine = null
        this@ModelManagerImpl.source = null
        this@ModelManagerImpl.roomId = null
        _modelState.value = ModelState.Idle

        if (convToClose != null || engineToClose != null) {
            cleanupScope.launch {
                try {
                    Log.i(TAG, "Closing Conversation and Engine on IO...")
                    convToClose?.close()
                    engineToClose?.close()
                } catch (e: Throwable) {
                    Log.e(TAG, "Error closing engine: ${e.localizedMessage}", e)
                    _modelState.value = ModelState.Error("Error closing engine: ${e.localizedMessage}", e)
                }
            }
        }
    }
}
