package com.example.jsync.core.helpers

import com.example.jsync.core.tools.MainTasksTools
import com.example.jsync.core.tools.TaskForRoomTools
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
import com.google.ai.edge.litertlm.ToolSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class AgentSource {
    PERSONAL_TASKS,
    TASK_ROOMS
}

/**
 * Global session holder for the active AI agent context:
 * - [currentSource]: nullable origin screen/mode deciding whether operations may proceed
 * - [currentRoomId]: nullable active room ID when [currentSource] is [AgentSource.TASK_ROOMS]
 * - [currentSystemPrompt]: system instructions tailored to [currentSource] and [currentRoomId]
 * - [currentToolSets]: active LiteRT-LM [ToolSet]s tailored to [currentSource]
 */
class AgentContextHolder(
    private val mainTasksTools: MainTasksTools,
    private val taskForRoomTools: TaskForRoomTools,
    private val taskRoomDao: TaskRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val taskRoomSettingsDao: TaskRoomSettingsDao,
    private val roomUserDao: RoomUserDao,
    private val dataStore: prefDatastore
) {
    private val _currentSource = MutableStateFlow<AgentSource?>(null)
    val currentSource: StateFlow<AgentSource?> = _currentSource.asStateFlow()

    private val _currentRoomId = MutableStateFlow<String?>(null)
    val currentRoomId: StateFlow<String?> = _currentRoomId.asStateFlow()

    private val _currentSystemPrompt = MutableStateFlow<String?>(null)
    val currentSystemPrompt: StateFlow<String?> = _currentSystemPrompt.asStateFlow()

    private val _currentToolSets = MutableStateFlow<List<ToolSet>>(emptyList())
    val currentToolSets: StateFlow<List<ToolSet>> = _currentToolSets.asStateFlow()

    suspend fun setAgentSource(source: AgentSource?, roomId: String? = null) {
        when (source) {
            null -> clear()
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
                val roomPrompt = withContext(Dispatchers.IO) {
                    buildRoomTasksSystemPrompt(targetRoomId)
                }
                _currentRoomId.value = targetRoomId
                taskForRoomTools.activeRoomId = targetRoomId
                _currentSystemPrompt.value = roomPrompt
                _currentToolSets.value = listOf(taskForRoomTools)
                _currentSource.value = AgentSource.TASK_ROOMS
            }
        }
    }

    fun clear() {
        taskForRoomTools.activeRoomId = null
        _currentRoomId.value = null
        _currentSource.value = null
        _currentSystemPrompt.value = null
        _currentToolSets.value = emptyList()
    }

    private fun buildPersonalTasksSystemPrompt(): String {
        val todayStartMs = timeHelper.getStartOfDay(System.currentTimeMillis())
        val todayEndMs = timeHelper.getEndOfDay(System.currentTimeMillis())
        val formattedDate = timeHelper.formatDate(todayStartMs)

        return """
            You are JSync's intelligent personal task management assistant.
            You have access to Personal Task Tools: createTask, readTask, readAllTasks, updateTask, deleteTask.

            Today's date is $formattedDate.
            - Start of day (12 AM) timestamp in milliseconds: $todayStartMs. Use this as belongsToDate for today's tasks.
            - End of day (11:59 PM) timestamp in milliseconds: $todayEndMs. Use this as expiryTime for expirable tasks expiring today.
            When a user asks to add, create, update, load, list, or delete personal tasks, use these exact timestamps for date and expiry parameters in tool calls.

            STRICT TOOL CALLING & RESPONSE RULES:
            1. You can ONLY manage personal tasks. If the user asks to create a room, join a room, leave/update/delete a room, list rooms, or manage any room or room-related task, DENY the request politely WITHOUT calling any tool.
            2. NEVER fabricate, guess, or fall back to random IDs when updating or deleting a task. Look up tasks first with readAllTasks or readTask if you need an exact task ID.
            3. If a task cannot be found or is ambiguous, stop and ask the user instead of guessing.
            4. Whenever a tool call succeeds, always give a clear confirmation response to the user summarizing what was done. If a tool returns an Error, explain it clearly without claiming success.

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
                val expiryTime: Long? = null,
                val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
            )

            Field values:
            type: 0 -> Expirable, 1 -> Daily, 2 -> Recurring, 3 -> Long Running
            priority: 0 -> Low, 1 -> Medium, 2 -> High
            syncState: TO_BE_CREATED, TO_BE_UPDATED, TO_BE_DELETED, SYNCED, UNSYNCED, SYNCING, FAILED
        """.trimIndent()
    }

    private suspend fun buildRoomTasksSystemPrompt(roomId: String): String {
        val todayStartMs = timeHelper.getStartOfDay(System.currentTimeMillis())
        val todayEndMs = timeHelper.getEndOfDay(System.currentTimeMillis())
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
            - End of day (11:59 PM) timestamp in milliseconds: $todayEndMs. Use this as expiryTime for expirable tasks expiring today.

            STRICT DENIAL, SCOPE & TOOL CALLING RULES:
            1. If the user asks to create a room, join a room, leave a room, rename/update/delete a room, change room settings, list rooms, view/add/remove room members, or perform ANY room-level operation (or anything involving a different room), IMMEDIATELY DENY the request politely WITHOUT calling ANY existing tool. Never substitute createTaskForRoom or any other tool for a room-level request.
            2. ALWAYS use the current Room ID (`taskRoomId = "$roomId"`) for EVERY tool call. Never invent, change, or guess another room ID.
            3. NEVER fabricate, guess, or fall back to random IDs for taskId, taskForRoomId, or assigneeId. Call getTasksForRoomByDate / getAllTasksForRoom for task IDs, and match members by name or email to use the exact User IDs listed under Active Room Members above for assigneeId (never pass an email string as assigneeId). If an assignee or task cannot be found, stop and ask the user instead of guessing.
            4. Respect room permissions: if the user is not allowed to create/update/delete or assign tasks (or a tool returns a permission Error), explain the denial clearly without claiming success. Any active member may mark or unmark tasks as completed via toggleRoomTaskCompletion.
            5. Whenever a tool call succeeds, provide a clear confirmation response summarizing what was completed.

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
                val expiryTime: Long? = null,
                val version: Long = 1L,
                val isDeleted: Boolean = false,
                val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED,
                val hasRead: Boolean = false
            )

            Field values:
            type: 0 -> Expirable, 1 -> Daily, 2 -> Recurring, 3 -> Long Running
            priority: 0 -> Low, 1 -> Medium, 2 -> High
            syncState: TO_BE_CREATED, TO_BE_UPDATED, TO_BE_DELETED, SYNCED, UNSYNCED, SYNCING, FAILED
        """.trimIndent()
    }
}
