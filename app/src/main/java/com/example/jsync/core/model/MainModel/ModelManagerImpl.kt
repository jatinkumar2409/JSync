package com.example.jsync.core.model.MainModel

import android.content.Context
import android.util.Log
import com.example.jsync.core.helpers.ModelDownloader
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.tools.MainTasksTools
import com.example.jsync.data.models.ModelState
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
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

class ModelManagerImpl(
    private val context: Context,
    private val modelDownloader: ModelDownloader,
    private val mainTasksTools: MainTasksTools
) : ModelManager {

    companion object {
        private const val TAG = "ModelManagerImpl"
    }

    private fun buildSystemPrompt(): String {
        val todayStartMs = timeHelper.getStartOfDay(System.currentTimeMillis())
        val todayEndMs = timeHelper.getEndOfDay(System.currentTimeMillis())
        val formattedDate = timeHelper.formatDate(todayStartMs)
        return """
            You are JSync's intelligent task management assistant.
            You have access to tools to create, update, load, list, and delete tasks and task completions.
            Today's date is $formattedDate.
            - Start of day (12 AM) timestamp in milliseconds: $todayStartMs. Use this as belongsToDate for today's tasks.
            - End of day (11:59 PM) timestamp in milliseconds: $todayEndMs. Use this as expiryTime for temporary or expirable tasks expiring today.
            When a user asks to add, create, update, load, list, or delete tasks, use these exact timestamps for date and expiry parameters in tool calls.
            
            
            
            @Entity(tableName = "tasks")
            data class TaskEntity(
                @PrimaryKey(autoGenerate = false)
                val id : String ,
                val taskName : String ,
                val userId : String ,
                val dueAt : Long? ,
                val type : Int ,
                val priority : Int ,
                val hasDone : Boolean ,
                val tags : String ,
                val version : Long = 1L ,
                val updatedAt : Long ,
                val belongsToDate : Long = System.currentTimeMillis() ,
                val expiryTime : Long? = null ,
                val syncState : SYNC_STATE = SYNC_STATE.UNSYNCED
            ) 
            
            This is task entity . This represents a task in the application. 
            type field can have 3 values : 0 -> Expirable , 1 -> Default , 2 -> Recurring
            priority field can have 3 values : 0 -> Low , 1 -> Medium , 2 -> High 
            syncState field can have 7 values : 0 -> TO_BE_CREATED , 1 -> TO_BE_UPDATED , 2 -> TO_BE_DELETED , 3 -> SYNCED , 4 -> UNSYNCED , 5 -> SYNCING , 6 -> FAILED
            
        """.trimIndent()

    }

    private val _modelState = MutableStateFlow<ModelState>(ModelState.Idle)
    override val modelState: StateFlow<ModelState> = _modelState.asStateFlow()

    private var engine: Engine? = null
    private var conversation: Conversation? = null

    init {
        try {
            Engine.setNativeMinLogSeverity(LogSeverity.VERBOSE)
            Log.d(TAG, "LiteRT native log severity set to VERBOSE")
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to set native log severity", e)
        }
    }

    override suspend fun initialize(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (engine != null && conversation != null) {
                Log.d(TAG, "Engine and conversation already initialized.")
                _modelState.value = ModelState.Ready
                return@withContext Result.success(Unit)
            }

            Log.i(TAG, "Starting LiteRT Model Engine initialization...")
            _modelState.value = ModelState.Initializing

            val modelFile = modelDownloader.getModelFile()
            Log.d(TAG, "Model file path: ${modelFile.absolutePath}, exists: ${modelFile.exists()}, length: ${modelFile.length()} bytes (${modelFile.length() / (1024 * 1024)} MB)")

            require(modelFile.exists() && modelFile.length() > 0L) {
                "Model file not found or empty: ${modelFile.absolutePath}"
            }

            val cacheDir = context.cacheDir.absolutePath
            Log.d(TAG, "Cache dir: $cacheDir")

            val engineConfig = EngineConfig(
                modelPath = modelFile.absolutePath,
                cacheDir = cacheDir,
                backend = Backend.CPU()
            )

            Log.i(TAG, "Creating Engine instance with Backend.CPU()...")
            val newEngine = Engine(engineConfig)

            Log.i(TAG, "Calling newEngine.initialize()...")
            newEngine.initialize()
            Log.i(TAG, "newEngine.initialize() completed successfully!")

            val systemPrompt = buildSystemPrompt()
            Log.d(TAG, "Dynamic System Instructions:\n$systemPrompt")

            val conversationConfig = ConversationConfig(
                systemInstruction = Contents.of(systemPrompt),
                tools = listOf(tool(mainTasksTools)),
                automaticToolCalling = true
            )

            Log.i(TAG, "Creating Conversation from Engine...")
            val newConversation = newEngine.createConversation(conversationConfig)

            engine = newEngine
            conversation = newConversation

            _modelState.value = ModelState.Ready
            Log.i(TAG, "ModelManager initialization FULLY COMPLETE.")

            Result.success(Unit)
        } catch (e: Throwable) {
            Log.e(TAG, "Model initialization FAILED with ${e.javaClass.name}: ${e.message}", e)
            Log.e(TAG, "Stack trace:\n${Log.getStackTraceString(e)}")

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
            if (conversation == null || engine == null) {
                Log.w(TAG, "Conversation or engine null. Initializing now...")
                val initResult = initialize()
                if (initResult.isFailure) {
                    val ex = initResult.exceptionOrNull() ?: IllegalStateException("Engine initialization failed.")
                    Log.e(TAG, "Auto-initialization failed during processMessage", ex)
                    throw ex
                }
            }

            val conv = conversation ?: throw IllegalStateException("Conversation is null after initialization")

            _modelState.value = ModelState.Processing("")
            val responseBuilder = StringBuilder()

            Log.d(TAG, "Processing prompt: '$userMessage'")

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
