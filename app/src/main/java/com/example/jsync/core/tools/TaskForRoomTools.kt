package com.example.jsync.core.tools

import android.util.Log
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.domain.tasksForRoom.usecases.AddTaskCompletionForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.AddTaskForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.AssignUserToTaskUseCase
import com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskCompletionForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.GetTasksForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.LoadTaskCompletionsForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.LoadTasksForRoomByDateUseCase
import com.example.jsync.domain.tasksForRoom.usecases.MarkTaskForRoomCompletionUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RemoveTaskAssignmentUseCase
import com.example.jsync.domain.tasksForRoom.usecases.UpdateTaskForRoomUseCase
import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.UUID

class TaskForRoomTools(
    private val addTaskForRoomUseCase: AddTaskForRoomUseCase,
    private val updateTaskForRoomUseCase: UpdateTaskForRoomUseCase,
    private val deleteTaskForRoomUseCase: DeleteTaskForRoomUseCase,
    private val markTaskForRoomCompletionUseCase: MarkTaskForRoomCompletionUseCase,
    private val getTasksForRoomUseCase: GetTasksForRoomUseCase,
    private val loadTasksForRoomByDateUseCase: LoadTasksForRoomByDateUseCase,
    private val loadTaskCompletionsForRoomUseCase: LoadTaskCompletionsForRoomUseCase,
    private val addTaskCompletionForRoomUseCase: AddTaskCompletionForRoomUseCase,
    private val deleteTaskCompletionForRoomUseCase: DeleteTaskCompletionForRoomUseCase,
    private val assignUserToTaskUseCase: AssignUserToTaskUseCase,
    private val removeTaskAssignmentUseCase: RemoveTaskAssignmentUseCase,
    private val taskRoomDao: TaskRoomDao,
    private val taskForRoomDao: TaskForRoomDao,
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val roomUserDao: RoomUserDao,
    private val taskRoomTools: TaskRoomTools,
    private val dataStore: prefDatastore
) : ToolSet {

    companion object {
        private const val TAG = "TaskForRoomTools"
    }

    @Volatile
    var activeRoomId: String? = null

    @Volatile
    private var currentUserId: String = ""
    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        scope.launch {
            try {
                dataStore.userId.collect { id ->
                    currentUserId = id ?: ""
                    Log.d(TAG, "Updated currentUserId from Datastore: '$currentUserId'")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error collecting userId from Datastore", e)
            }
        }
    }

    private fun requireAuthenticatedUser(): String? {
        return currentUserId.takeIf { it.isNotBlank() }
    }

    private fun resolveTargetRoomId(requestedRoomId: String): Pair<String?, String?> {
        val scopedRoomId = activeRoomId
        if (scopedRoomId.isNullOrBlank()) {
            return null to "Error: No active room is currently selected."
        }
        val trimmedRequest = requestedRoomId.trim()
        if (trimmedRequest.isNotBlank() && trimmedRequest != scopedRoomId) {
            return null to "Error: Denied. Operations are strictly limited to the current room '$scopedRoomId'; you cannot access or create tasks in another room ('$trimmedRequest')."
        }
        return scopedRoomId to null
    }

    private suspend fun requireValidRoom(requestedRoomId: String): Pair<TaskRoom?, String?> {
        val (targetRoomId, scopeErr) = resolveTargetRoomId(requestedRoomId)
        if (scopeErr != null || targetRoomId == null) {
            return null to (scopeErr ?: "Error: No active room selected.")
        }
        val room = taskRoomDao.getTaskRoomById(targetRoomId)
        if (room == null || room.isDeleted) {
            return null to "Error: Room not found with ID '$targetRoomId'."
        }
        return room to null
    }

    private suspend fun requireExistingRoomTask(
        requestedRoomId: String,
        taskId: String
    ): Pair<TaskForRoom?, String?> {
        val (room, roomErr) = requireValidRoom(requestedRoomId)
        if (roomErr != null || room == null) return null to roomErr

        if (taskId.isBlank()) {
            return null to "Error: 'taskId' is required. Call getTasksForRoomByDate or getAllTasksForRoom first to obtain the exact task ID."
        }
        val existingTask = taskForRoomDao.getTaskForRoomById(taskId)
        if (existingTask == null || existingTask.isDeleted || existingTask.taskRoomId != room.id) {
            return null to "Error: Task with ID '$taskId' was not found in current room '${room.id}'."
        }
        return existingTask to null
    }

    private fun formatRoomTaskHumanely(
        task: TaskForRoom,
        isCompleted: Boolean,
        unreadDiscussionCount: Int = 0
    ): String {
        val priorityText = when (task.priority) {
            0 -> "Low"
            1 -> "Medium"
            2 -> "High"
            else -> "Normal"
        }
        val statusText = if (isCompleted) "Completed ✓" else "Pending ⏳"
        val dueText = if (task.dueAt != null && task.dueAt > 0) {
            ", Due: ${timeHelper.formatDate(task.dueAt)}"
        } else ""
        val contextText = if (task.context.isNotBlank()) ", Context: ${task.context}" else ""
        val tagsText = if (task.tags.isNotBlank()) ", Tags: ${task.tags}" else ""
        val unreadText = if (unreadDiscussionCount > 0) ", Unread messages: $unreadDiscussionCount" else ""

        return "• \"${task.taskName}\" | Status: $statusText | Priority: $priorityText$dueText$contextText$tagsText$unreadText [Task ID: ${task.id}, Room ID: ${task.taskRoomId}]"
    }

    @Tool(description = "Lists members of the current active room with their userId, name, email, and admin status. Call this before assigning a user to a task so you have the exact assigneeId.")
    fun getRoomMembers(
        @ToolParam(description = "Current active room ID from the system prompt.") taskRoomId: String = ""
    ): String {
        return try {
            if (requireAuthenticatedUser() == null) {
                return "Error: User is not authenticated. User ID is empty."
            }
            runBlocking(Dispatchers.IO) {
                val (room, roomErr) = requireValidRoom(taskRoomId)
                if (roomErr != null || room == null) return@runBlocking roomErr ?: "Error: Room not found."

                val members = taskRoomMemberDao.getMembersForRoom(room.id).first()
                if (members.isEmpty()) {
                    return@runBlocking "No members found in room '${room.title}'."
                }
                val userIds = members.map { it.memberId }.distinct()
                val users = roomUserDao.getUsersByIdsList(userIds).associateBy { it.userId }
                members.joinToString("\n") { member ->
                    val user = users[member.memberId]
                    val name = user?.name?.ifBlank { "Unknown" } ?: "Unknown"
                    val email = user?.email ?: ""
                    val role = if (member.isAdmin) "Admin" else "Member"
                    "• $name ($email) | Role: $role [User ID: ${member.memberId}]"
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "getRoomMembers error", e)
            "Failed to load room members: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Creates a new task inside the current active room, optionally with assignees. Always uses the current active room ID.")
    fun createTaskForRoom(
        @ToolParam(description = "Current active room ID from the system prompt.") taskRoomId: String = "",
        @ToolParam(description = "Title or name of the task.") taskName: String,
        @ToolParam(description = "Optional detailed context or description of the task.") context: String = "",
        @ToolParam(description = "Due date timestamp in milliseconds. Pass null if no due date.") dueAt: Double? = null,
        @ToolParam(description = "Task type: 0 = Expirable, 1 = Default, 2 = Recurring.") type: Int = 1,
        @ToolParam(description = "Priority level: 0 = Low, 1 = Medium, 2 = High.") priority: Int = 1,
        @ToolParam(description = "Whether the task is completed/done.") hasDone: Boolean = false,
        @ToolParam(description = "Comma-separated tags associated with the task.") tags: String = "",
        @ToolParam(description = "Belongs-to date timestamp in milliseconds. Defaults to current time.") belongsToDate: Double = System.currentTimeMillis() + 0.0,
        @ToolParam(description = "Optional comma-separated user IDs to assign to this task.") assigneeIds: String = ""
    ): String {
        return try {
            val userId = requireAuthenticatedUser()
                ?: return "Error: User is not authenticated. User ID is empty."

            if (taskName.isBlank()) {
                return "Error: 'taskName' cannot be empty."
            }

            runBlocking(Dispatchers.IO) {
                val (targetRoomId, scopeErr) = resolveTargetRoomId(taskRoomId)
                if (scopeErr != null || targetRoomId == null) {
                    return@runBlocking scopeErr ?: "Error: No active room selected."
                }

                val requestedAssignees = assigneeIds.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()

                val dueAtLong = dueAt?.toLong()?.takeIf { it > 0L }
                val belongsToLong = if (belongsToDate > 0) belongsToDate.toLong() else System.currentTimeMillis()

                val entity = taskRoomTools.buildTaskForRoom(
                    id = UUID.randomUUID().toString(),
                    taskRoomId = targetRoomId,
                    taskName = taskName.trim(),
                    context = context.trim(),
                    creatorId = userId,
                    dueAt = dueAtLong,
                    type = type,
                    priority = priority,
                    hasDone = hasDone,
                    tags = tags.trim(),
                    belongsToDate = belongsToLong
                )

                val assigneeEntities = requestedAssignees.map { assigneeId ->
                    taskRoomTools.buildAssigneeEntity(
                        taskRoomId = targetRoomId,
                        taskForRoomId = entity.id,
                        assigneeId = assigneeId,
                        assignedBy = userId
                    )
                }

                val created = addTaskForRoomUseCase.execute(entity, assigneeEntities)
                val assigneeSuffix = if (assigneeEntities.isNotEmpty()) {
                    " with ${assigneeEntities.size} assignee(s)"
                } else ""
                "Room task '${created.taskName}' created successfully in room '$targetRoomId' (Task ID: ${created.id})$assigneeSuffix."
            }
        } catch (e: Exception) {
            Log.e(TAG, "createTaskForRoom error", e)
            "Failed to create room task: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Lists tasks in the current active room for a given date. Pass 0 for today's tasks.")
    fun getTasksForRoomByDate(
        @ToolParam(description = "Current active room ID from the system prompt.") taskRoomId: String = "",
        @ToolParam(description = "Date timestamp in milliseconds. Pass 0 for today.") belongsToDate: Double = 0.0
    ): String {
        return try {
            if (requireAuthenticatedUser() == null) {
                return "Error: User is not authenticated. User ID is empty."
            }
            val targetDate = if (belongsToDate > 0) belongsToDate.toLong() else System.currentTimeMillis()

            runBlocking(Dispatchers.IO) {
                val (room, roomErr) = requireValidRoom(taskRoomId)
                if (roomErr != null || room == null) return@runBlocking roomErr ?: "Error: Room not found."

                val taskItems = loadTasksForRoomByDateUseCase.execute(room.id, targetDate).first()
                val completions = loadTaskCompletionsForRoomUseCase.executeOfDate(room.id, targetDate).first()

                if (taskItems.isEmpty()) {
                    "No tasks found in room '${room.title}' for ${timeHelper.formatDate(targetDate)}."
                } else {
                    taskItems.joinToString("\n") { item ->
                        val isDone = if (item.task.type == 2) {
                            completions.any { it.taskForRoomId == item.task.id }
                        } else {
                            item.task.hasDone
                        }
                        formatRoomTaskHumanely(item.task, isDone, item.unreadMessagesCount)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "getTasksForRoomByDate error", e)
            "Failed to load room tasks for date: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Lists all active tasks in the current active room across all dates.")
    fun getAllTasksForRoom(
        @ToolParam(description = "Current active room ID from the system prompt.") taskRoomId: String = ""
    ): String {
        return try {
            if (requireAuthenticatedUser() == null) {
                return "Error: User is not authenticated. User ID is empty."
            }
            runBlocking(Dispatchers.IO) {
                val (room, roomErr) = requireValidRoom(taskRoomId)
                if (roomErr != null || room == null) return@runBlocking roomErr ?: "Error: Room not found."

                val tasks = getTasksForRoomUseCase.execute(room.id).first()
                val completions = loadTaskCompletionsForRoomUseCase.executeAll(room.id).first()
                if (tasks.isEmpty()) {
                    "No active tasks found in room '${room.title}'."
                } else {
                    tasks.joinToString("\n") { task ->
                        val isDone = if (task.type == 2) {
                            completions.any { it.taskForRoomId == task.id }
                        } else {
                            task.hasDone
                        }
                        formatRoomTaskHumanely(task, isDone)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "getAllTasksForRoom error", e)
            "Failed to load all tasks for room: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Updates an existing task in the current active room. Exact taskId is strictly required; never guess or use random IDs.")
    fun updateTaskForRoom(
        @ToolParam(description = "Current active room ID from the system prompt.") taskRoomId: String = "",
        @ToolParam(description = "Exact ID of the room task to update.") taskId: String,
        @ToolParam(description = "Optional new title/name for the task. Leave empty to keep existing.") newTaskName: String = "",
        @ToolParam(description = "Optional new context/description. Leave empty to keep existing.") newContext: String = "",
        @ToolParam(description = "Optional priority level (0 = Low, 1 = Medium, 2 = High). Pass -1 to keep existing.") priority: Int = -1,
        @ToolParam(description = "Optional completion status. Pass null to keep existing.") hasDone: Boolean? = null,
        @ToolParam(description = "Optional comma-separated tags. Leave empty to keep existing.") tags: String = "",
        @ToolParam(description = "Optional due date timestamp in milliseconds. Pass 0 to keep existing.") dueAt: Double = 0.0
    ): String {
        return try {
            if (requireAuthenticatedUser() == null) {
                return "Error: User is not authenticated. User ID is empty."
            }
            runBlocking(Dispatchers.IO) {
                val (existingTask, err) = requireExistingRoomTask(taskRoomId, taskId)
                if (err != null || existingTask == null) return@runBlocking err ?: "Error: Task not found."

                val updatedEntity = existingTask.copy(
                    taskName = if (newTaskName.isNotBlank()) newTaskName.trim() else existingTask.taskName,
                    context = if (newContext.isNotBlank()) newContext.trim() else existingTask.context,
                    priority = if (priority in 0..2) priority else existingTask.priority,
                    hasDone = hasDone ?: existingTask.hasDone,
                    tags = if (tags.isNotBlank()) tags.trim() else existingTask.tags,
                    dueAt = if (dueAt > 0) dueAt.toLong() else existingTask.dueAt
                )

                val updated = updateTaskForRoomUseCase.execute(updatedEntity)
                "Room task '${updated.taskName}' (ID: ${updated.id}) in room '${updated.taskRoomId}' updated successfully."
            }
        } catch (e: Exception) {
            Log.e(TAG, "updateTaskForRoom error", e)
            "Failed to update room task: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Marks an existing task in the current active room as completed or pending. Exact taskId is strictly required.")
    fun toggleRoomTaskCompletion(
        @ToolParam(description = "Current active room ID from the system prompt.") taskRoomId: String = "",
        @ToolParam(description = "Exact ID of the room task.") taskId: String,
        @ToolParam(description = "True to mark completed, false to mark pending.") isDone: Boolean
    ): String {
        return try {
            val userId = requireAuthenticatedUser()
                ?: return "Error: User is not authenticated. User ID is empty."

            runBlocking(Dispatchers.IO) {
                val (existingTask, err) = requireExistingRoomTask(taskRoomId, taskId)
                if (err != null || existingTask == null) return@runBlocking err ?: "Error: Task not found."

                if (existingTask.type != 2) {
                    if (isDone) {
                        markTaskForRoomCompletionUseCase.markAsCompleted(existingTask)
                    } else {
                        markTaskForRoomCompletionUseCase.unmarkAsCompleted(existingTask)
                    }
                } else {
                    if (isDone) {
                        val existingCompletion = taskCompletionForRoomDao.getTaskCompletionForRoomById(existingTask.id)
                        if (existingCompletion == null) {
                            addTaskCompletionForRoomUseCase.execute(
                                TaskCompletionForRoom(
                                    taskForRoomId = existingTask.id,
                                    completedBy = userId,
                                    completionDate = existingTask.belongsToDate,
                                    version = 1L,
                                    syncState = SYNC_STATE.TO_BE_CREATED
                                )
                            )
                        }
                    } else {
                        val existingCompletion = taskCompletionForRoomDao.getTaskCompletionForRoomById(existingTask.id)
                        if (existingCompletion != null) {
                            deleteTaskCompletionForRoomUseCase.execute(existingCompletion)
                        }
                    }
                }
                val statusLabel = if (isDone) "completed" else "pending"
                "Room task '${existingTask.taskName}' (ID: ${existingTask.id}) marked as $statusLabel successfully."
            }
        } catch (e: Exception) {
            Log.e(TAG, "toggleRoomTaskCompletion error", e)
            "Failed to toggle room task completion: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Deletes an existing task in the current active room. Exact taskId is strictly required; never guess or use random IDs.")
    fun deleteTaskForRoom(
        @ToolParam(description = "Current active room ID from the system prompt.") taskRoomId: String = "",
        @ToolParam(description = "Exact ID of the room task to delete.") taskId: String
    ): String {
        return try {
            if (requireAuthenticatedUser() == null) {
                return "Error: User is not authenticated. User ID is empty."
            }
            runBlocking(Dispatchers.IO) {
                val (existingTask, err) = requireExistingRoomTask(taskRoomId, taskId)
                if (err != null || existingTask == null) return@runBlocking err ?: "Error: Task not found."

                deleteTaskForRoomUseCase.execute(existingTask)
                "Room task '${existingTask.taskName}' (ID: ${existingTask.id}) deleted from room '${existingTask.taskRoomId}' successfully."
            }
        } catch (e: Exception) {
            Log.e(TAG, "deleteTaskForRoom error", e)
            "Failed to delete room task: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Assigns a room member to an existing task in the current active room. Requires exact taskForRoomId and assigneeId from getRoomMembers.")
    fun assignUserToRoomTask(
        @ToolParam(description = "Current active room ID from the system prompt.") taskRoomId: String = "",
        @ToolParam(description = "Exact ID of the room task.") taskForRoomId: String,
        @ToolParam(description = "Exact user ID of the room member to assign.") assigneeId: String
    ): String {
        return try {
            val userId = requireAuthenticatedUser()
                ?: return "Error: User is not authenticated. User ID is empty."

            if (assigneeId.isBlank()) {
                return "Error: 'assigneeId' is required. Call getRoomMembers first to obtain the member's user ID."
            }

            runBlocking(Dispatchers.IO) {
                val (existingTask, err) = requireExistingRoomTask(taskRoomId, taskForRoomId)
                if (err != null || existingTask == null) return@runBlocking err ?: "Error: Task not found."

                val entity = taskRoomTools.buildAssigneeEntity(
                    taskRoomId = existingTask.taskRoomId,
                    taskForRoomId = taskForRoomId,
                    assigneeId = assigneeId,
                    assignedBy = userId
                )
                assignUserToTaskUseCase.execute(entity)
                "User '$assigneeId' assigned to task '${existingTask.taskName}' (ID: $taskForRoomId) successfully."
            }
        } catch (e: Exception) {
            Log.e(TAG, "assignUserToRoomTask error", e)
            "Failed to assign user to room task: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Removes a user assignment from an existing task in the current active room. Requires exact taskForRoomId and assigneeId.")
    fun removeTaskAssignment(
        @ToolParam(description = "Current active room ID from the system prompt.") taskRoomId: String = "",
        @ToolParam(description = "Exact ID of the room task.") taskForRoomId: String,
        @ToolParam(description = "Exact user ID of the assignee to remove.") assigneeId: String
    ): String {
        return try {
            if (requireAuthenticatedUser() == null) {
                return "Error: User is not authenticated. User ID is empty."
            }

            if (assigneeId.isBlank()) {
                return "Error: 'assigneeId' is required."
            }

            runBlocking(Dispatchers.IO) {
                val (existingTask, err) = requireExistingRoomTask(taskRoomId, taskForRoomId)
                if (err != null || existingTask == null) return@runBlocking err ?: "Error: Task not found."

                val existingAssignee = taskAssigneeForRoomDao.getAssignee(existingTask.taskRoomId, taskForRoomId, assigneeId)
                    ?: return@runBlocking "Error: User '$assigneeId' is not assigned to task '$taskForRoomId'."

                removeTaskAssignmentUseCase.execute(existingAssignee)
                "Removed assignment for user '$assigneeId' from task '${existingTask.taskName}' (ID: $taskForRoomId) successfully."
            }
        } catch (e: Exception) {
            Log.e(TAG, "removeTaskAssignment error", e)
            "Failed to remove task assignment: ${e.localizedMessage ?: "Unknown error"}"
        }
    }
}
