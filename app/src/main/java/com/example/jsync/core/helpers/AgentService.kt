package com.example.jsync.core.helpers

import com.example.jsync.core.model.MainModel.ModelManager
import com.example.jsync.core.tools.MainTasksTools
import com.example.jsync.core.tools.TaskForRoomTools
import com.example.jsync.data.models.ModelState
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
import com.google.ai.edge.litertlm.ToolSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class AgentSource {
    PERSONAL_TASKS,
    TASK_ROOMS
}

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

/**
 * Application-scoped service owning AI agent session state, source switching,
 * prompt/tool assembly, background message streaming, and completion updates so
 * [AgentConversationViewModel] stays thin and leaving the screen never leaves
 * streamed bubbles stuck in loading state.
 */
class AgentService(
    private val modelManager: ModelManager,
    private val mainTasksTools: MainTasksTools,
    private val taskForRoomTools: TaskForRoomTools,
    private val taskRoomDao: TaskRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val taskRoomSettingsDao: TaskRoomSettingsDao,
    private val roomUserDao: RoomUserDao,
    private val dataStore: prefDatastore,
    private val serviceScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    val modelState: StateFlow<ModelState> = modelManager.modelState

    private val _currentSource = MutableStateFlow<AgentSource?>(null)
    val currentSource: StateFlow<AgentSource?> = _currentSource.asStateFlow()

    private val _currentRoomId = MutableStateFlow<String?>(null)
    val currentRoomId: StateFlow<String?> = _currentRoomId.asStateFlow()

    private val _currentSystemPrompt = MutableStateFlow<String?>(null)
    val currentSystemPrompt: StateFlow<String?> = _currentSystemPrompt.asStateFlow()

    private val _currentToolSets = MutableStateFlow<List<ToolSet>>(emptyList())
    val currentToolSets: StateFlow<List<ToolSet>> = _currentToolSets.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private var initJob: Job? = null
    private var processingJob: Job? = null

    fun setSource(source: AgentSource, roomId: String? = null) {
        val normalizedRoomId = if (source == AgentSource.TASK_ROOMS) roomId?.takeIf { it.isNotBlank() } else null
        val previousSource = _currentSource.value
        val previousRoomId = _currentRoomId.value
        val isModelDifferent = modelManager.source != source || modelManager.roomId != normalizedRoomId

        if (previousSource != source || previousRoomId != normalizedRoomId || isModelDifferent) {
            initJob?.cancel()
            initJob = serviceScope.launch {
                processingJob?.cancelAndJoin()
                setAgentSourceInternal(source, normalizedRoomId)
                initializeModelInternal()
            }
        } else if (modelState.value is ModelState.Idle && initJob?.isActive != true) {
            initJob = serviceScope.launch {
                initializeModelInternal()
            }
        }
    }

    fun sendMessage(rawPrompt: String) {
        val activeSource = _currentSource.value ?: return
        val activeRoomId = _currentRoomId.value
        val promptText = rawPrompt.trim()
        if (promptText.isBlank()) return

        val currentState = modelState.value
        if (currentState is ModelState.Processing ||
            currentState is ModelState.Initializing ||
            processingJob?.isActive == true
        ) {
            return
        }

        val userMessage = ChatMessage(
            sender = MessageSender.USER,
            text = promptText
        )
        val agentMessageId = UUID.randomUUID().toString()
        val agentPlaceholder = ChatMessage(
            id = agentMessageId,
            sender = MessageSender.AGENT,
            text = "",
            isStreaming = true
        )

        addMessagePair(userMessage, agentPlaceholder)

        processingJob = serviceScope.launch {
            val systemPrompt = _currentSystemPrompt.value.orEmpty()
            val toolSets = _currentToolSets.value
            val result = modelManager.processMessage(
                source = activeSource,
                roomId = activeRoomId,
                systemPrompt = systemPrompt,
                toolSets = toolSets,
                userMessage = promptText,
                onToken = { token ->
                    appendAgentToken(agentMessageId, token)
                }
            )

            val currentText = _messages.value
                .find { it.id == agentMessageId }
                ?.text
                .orEmpty()
            val finalContent = if (result.isSuccess) {
                currentText.ifBlank { result.getOrDefault("") }
            } else {
                "Error: ${result.exceptionOrNull()?.localizedMessage ?: "Failed to generate response"}"
            }
            completeAgentMessage(agentMessageId, finalContent)
        }
    }

    fun retryInitialization() {
        if (_currentSource.value == null) return
        initJob?.cancel()
        initJob = serviceScope.launch {
            initializeModelInternal()
        }
    }

    fun clearMessages() {
        _messages.value = emptyList()
    }

    fun clear() {
        initJob?.cancel()
        processingJob?.cancel()
        taskForRoomTools.activeRoomId = null
        _currentRoomId.value = null
        _currentSource.value = null
        _currentSystemPrompt.value = null
        _currentToolSets.value = emptyList()
        _messages.value = emptyList()
        modelManager.resetConversation()
    }

    private suspend fun setAgentSourceInternal(source: AgentSource, roomId: String?) = withContext(Dispatchers.IO) {
        _messages.value = emptyList()

        when (source) {
            AgentSource.PERSONAL_TASKS -> {
                _currentRoomId.value = null
                taskForRoomTools.activeRoomId = null
                _currentSystemPrompt.value = buildPersonalTasksSystemPrompt()
                _currentToolSets.value = listOf(mainTasksTools)
                _currentSource.value = AgentSource.PERSONAL_TASKS
            }
            AgentSource.TASK_ROOMS -> {
                val targetRoomId = roomId?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("roomId is required when AgentSource is TASK_ROOMS.")
                val roomPrompt = buildRoomTasksSystemPrompt(targetRoomId)
                _currentRoomId.value = targetRoomId
                taskForRoomTools.activeRoomId = targetRoomId
                _currentSystemPrompt.value = roomPrompt
                _currentToolSets.value = listOf(taskForRoomTools)
                _currentSource.value = AgentSource.TASK_ROOMS
            }
        }
    }

    private suspend fun initializeModelInternal() {
        val activeSource = _currentSource.value ?: return
        val activeRoomId = _currentRoomId.value
        val systemPrompt = _currentSystemPrompt.value ?: return
        val toolSets = _currentToolSets.value

        modelManager.initialize(
            source = activeSource,
            roomId = activeRoomId,
            systemPrompt = systemPrompt,
            toolSets = toolSets
        )
    }

    private fun addMessagePair(userMessage: ChatMessage, agentPlaceholder: ChatMessage) {
        _messages.update { it + userMessage + agentPlaceholder }
    }

    private fun appendAgentToken(agentMessageId: String, token: String) {
        _messages.update { currentList ->
            currentList.map { msg ->
                if (msg.id == agentMessageId) {
                    msg.copy(text = msg.text + token)
                } else {
                    msg
                }
            }
        }
    }

    private fun completeAgentMessage(agentMessageId: String, finalContent: String) {
        _messages.update { currentList ->
            currentList.map { msg ->
                if (msg.id == agentMessageId) {
                    msg.copy(text = finalContent, isStreaming = false)
                } else {
                    msg
                }
            }
        }
    }

    private fun buildPersonalTasksSystemPrompt(): String {
        val todayStartMs = timeHelper.getStartOfDay(System.currentTimeMillis())
        val formattedDate = timeHelper.formatDate(todayStartMs)

        return """
            You are JSync's intelligent personal task management assistant.
            You have access to Personal Task Tools: createTask, readTask, readAllTasks, updateTask, toggleTaskCompletion, deleteTask.

            Today's date is $formattedDate.
            - Start of day (12 AM) timestamp in milliseconds: $todayStartMs. Use this as belongsToDate for today's tasks.
            When a user asks to add, create, update, load, list, or delete personal tasks, use this exact timestamp for date parameters in tool calls.

            STRICT TOOL CALLING & RESPONSE RULES:
            1. You can ONLY manage personal tasks. If the user asks to create a room, join a room, leave/update/delete a room, list rooms, or manage any room or room-related task, DENY the request politely WITHOUT calling any tool.
            2. NEVER fabricate, guess, or fall back to random IDs when updating, completing, or deleting a task. Look up tasks first with readAllTasks or readTask if you need an exact task ID.
            3. If a task cannot be found or is ambiguous, stop and ask the user instead of guessing.
            4. Whenever a tool call succeeds, always give a clear confirmation response to the user summarizing what was done. If a tool returns an Error, explain it clearly without claiming success.
            5. RECURRING TASKS (type = 2): NEVER mark a recurring task as done by setting hasDone = true in createTask or updateTask. ALWAYS call toggleTaskCompletion(taskId, isDone, completionDate) to create or remove the completion record for that day (pass completionDate = 0 for today). Use toggleTaskCompletion for completing/uncompleting Daily (1) and Long Running (3) tasks as well.

            Personal Task Schema:
            @Entity(tableName = "tasks")
            data class TaskEntity(
                @PrimaryKey(autoGenerate = false)
                val id: String,
                val taskName: String,
                val userId: String,
                val dueAt: Long?,
                val type: Int,
                val priority: Int,
                val hasDone: Boolean,
                val tags: String,
                val version: Long = 1L,
                val updatedAt: Long,
                val belongsToDate: Long = System.currentTimeMillis(),
                val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
            )

            Field values:
            type: 1 -> Daily, 2 -> Recurring, 3 -> Long Running
            priority: 0 -> Low, 1 -> Medium, 2 -> High
            syncState: TO_BE_CREATED, TO_BE_UPDATED, TO_BE_DELETED, SYNCED, UNSYNCED, SYNCING, FAILED
        """.trimIndent()
    }

    private suspend fun buildRoomTasksSystemPrompt(roomId: String): String {
        val todayStartMs = timeHelper.getStartOfDay(System.currentTimeMillis())
        val formattedDate = timeHelper.formatDate(todayStartMs)

        val room = taskRoomDao.getTaskRoomById(roomId)
        val roomTitle = room?.title?.ifBlank { "Untitled Room" } ?: "Unknown Room"
        val roomCreatorId = room?.creatorId ?: "Unknown"
        val userId = dataStore.userId.first().orEmpty()
        val currentMember = if (userId.isNotBlank()) taskRoomMemberDao.getMember(userId, roomId) else null
        val settings = taskRoomSettingsDao.getSettingsForRoom(roomId)
        val members = taskRoomMemberDao.getMembersForRoom(roomId).first()
        val memberUserIds = members.map { it.memberId }.distinct()
        val usersMap = if (memberUserIds.isNotEmpty()) {
            roomUserDao.getUsersByIdsList(memberUserIds).associateBy { it.userId }
        } else {
            emptyMap()
        }

        val isCreator = room != null && room.creatorId == userId
        val isActiveMember = currentMember != null && currentMember.removedOn == null
        val isAdmin = isCreator || (isActiveMember && currentMember.isAdmin)
        val canManageTasks = isAdmin || (isActiveMember && settings?.allowMembersToCreateTasks == true)
        val canAssignTasks = isAdmin || (isActiveMember && settings?.allowMembersToAssignTasks == true)

        val userRoleLabel = when {
            isCreator -> "Creator & Admin"
            isAdmin -> "Admin"
            isActiveMember -> "Member"
            else -> "Not an active member"
        }

        val membersSummary = if (members.isEmpty()) {
            "No members cached locally."
        } else {
            members.joinToString("\n") { m ->
                val profile = usersMap[m.memberId]
                val name = profile?.name?.ifBlank { "Unknown" } ?: "Unknown"
                val email = profile?.email?.ifBlank { "No email" } ?: "No email"
                val role = if (m.memberId == roomCreatorId) "Creator/Admin" else if (m.isAdmin) "Admin" else "Member"
                "  - $name ($role) [Email: $email, User ID: ${m.memberId}]"
            }
        }

        return """
            You are JSync's intelligent room task assistant, strictly scoped to managing tasks and task assignments inside a single room.

            ACTIVE ROOM CONTEXT:
            - Current Room ID (taskRoomId): $roomId
            - Current Room Name: $roomTitle
            - Room Creator ID: $roomCreatorId
            - Current User ID: ${userId.ifBlank { "Unknown" }}
            - Current User Role: $userRoleLabel
            - Can Create / Update / Delete Tasks: $canManageTasks (allowMembersToCreateTasks = ${settings?.allowMembersToCreateTasks ?: false})
            - Can Assign / Remove Task Assignees: $canAssignTasks (allowMembersToAssignTasks = ${settings?.allowMembersToAssignTasks ?: false})
            - Can Mark / Unmark Tasks Completed: $isActiveMember
            - Active Room Members:
            $membersSummary

            AVAILABLE TOOLS (ONLY TASKS & ASSIGNMENTS FOR CURRENT ROOM '$roomId'):
            createTaskForRoom, getTasksForRoomByDate, getAllTasksForRoom, updateTaskForRoom, toggleRoomTaskCompletion, deleteTaskForRoom, assignUserToRoomTask, removeTaskAssignment.

            Today's date is $formattedDate.
            - Start of day (12 AM) timestamp in milliseconds: $todayStartMs. Use this as belongsToDate for today's tasks.

            STRICT DENIAL, SCOPE & TOOL CALLING RULES:
            1. If the user asks to create a room, join a room, leave a room, rename/update/delete a room, change room settings, list rooms, view/add/remove room members, or perform ANY room-level operation (or anything involving a different room), IMMEDIATELY DENY the request politely WITHOUT calling ANY existing tool. Never substitute createTaskForRoom or any other tool for a room-level request.
            2. ALWAYS use the current Room ID (`taskRoomId = "$roomId"`) for EVERY tool call. Never invent, change, or guess another room ID.
            3. NEVER fabricate, guess, or fall back to random IDs for taskId, taskForRoomId, or assigneeId. Call getTasksForRoomByDate / getAllTasksForRoom for task IDs, and match members by name or email to use the exact User IDs listed under Active Room Members above for assigneeId (never pass an email string as assigneeId). If an assignee or task cannot be found, stop and ask the user instead of guessing.
            4. Respect room permissions: if the user is not allowed to create/update/delete or assign tasks (or a tool returns a permission Error), explain the denial clearly without claiming success. Any active member may mark or unmark tasks as completed via toggleRoomTaskCompletion.
            5. Whenever a tool call succeeds, provide a clear confirmation response summarizing what was completed.
            6. RECURRING TASKS (type = 2): NEVER mark a recurring room task as done by setting hasDone = true in createTaskForRoom or updateTaskForRoom. ALWAYS call toggleRoomTaskCompletion(taskRoomId, taskId, isDone, completionDate) to create or remove the completion record for that day (pass completionDate = 0 for today).

            Room Task Schema:
            @Entity(tableName = "taskForRooms")
            data class TaskForRoom(
                @PrimaryKey(autoGenerate = false)
                val id: String,
                val taskRoomId: String,
                val taskName: String,
                val context: String = "",
                val creatorId: String,
                val dueAt: Long? = null,
                val type: Int,
                val priority: Int,
                val hasDone: Boolean = false,
                val tags: String = "",
                val updatedAt: Long = 0L,
                val belongsToDate: Long = 0L,
                val version: Long = 1L,
                val isDeleted: Boolean = false,
                val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED,
                val hasRead: Boolean = false
            )

            Field values:
            type: 1 -> Daily, 2 -> Recurring, 3 -> Long Running
            priority: 0 -> Low, 1 -> Medium, 2 -> High
            syncState: TO_BE_CREATED, TO_BE_UPDATED, TO_BE_DELETED, SYNCED, UNSYNCED, SYNCING, FAILED
        """.trimIndent()
    }
}
