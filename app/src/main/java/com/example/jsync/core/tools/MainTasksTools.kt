package com.example.jsync.core.tools

import android.util.Log
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.domain.tasks.usecases.AddTaskUseCase
import com.example.jsync.domain.tasks.usecases.DeleteTaskUseCase
import com.example.jsync.domain.tasks.usecases.GetTasksOfDateUseCase
import com.example.jsync.domain.tasks.usecases.LoadAllTasksUseCase
import com.example.jsync.domain.tasks.usecases.UpdateTaskUseCase
import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.UUID

class MainTasksTools(
    private val addTaskUseCase: AddTaskUseCase,
    private val updateTaskUseCase: UpdateTaskUseCase,
    private val deleteTaskUseCase: DeleteTaskUseCase,
    private val loadAllTasksUseCase: LoadAllTasksUseCase,
    private val getTasksOfDateUseCase: GetTasksOfDateUseCase,
    private val dataStore: prefDatastore
) : ToolSet {

    companion object {
        private const val TAG = "MainTasksTools"
    }

    var currentUserId: String = ""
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

    private fun getActiveUserId(): String {
        return currentUserId
    }

    private fun formatTaskHumanely(task: TaskEntity): String {
        val priorityText = when (task.priority) {
            0 -> "Low"
            1 -> "Medium"
            2 -> "High"
            else -> "Normal"
        }
        val statusText = if (task.hasDone) "Completed ✓" else "Pending ⏳"
        val dueText = if (task.dueAt != null && task.dueAt > 0) {
            ", Due: ${timeHelper.formatDate(task.dueAt)}"
        } else ""
        val tagsText = if (task.tags.isNotBlank()) ", Tags: ${task.tags}" else ""

        return "• \"${task.taskName}\" | Status: $statusText | Priority: $priorityText$dueText$tagsText [ID: ${task.id}]"
    }

    // ==========================================
    // 5 Unified Tool Functions using Use Cases
    // ==========================================

    @Tool(description = "Creates a new task. Call this function when the user asks to add or create a task.")
    fun createTask(
        @ToolParam(description = "Optional Task ID. Pass empty string to auto-generate UUID.") id: String = "",
        @ToolParam(description = "Title or name of the task.") taskName: String,
        @ToolParam(description = "Due date timestamp in milliseconds. Pass null if no due date.") dueAt: Double? = null,
        @ToolParam(description = "Task type: 0 = Expirable, 1 = Daily, 2 = Recurring, 3 = Long Running.") type: Int = 1,
        @ToolParam(description = "Priority level: 0 = Low, 1 = Medium, 2 = High.") priority: Int = 1,
        @ToolParam(description = "Whether the task is completed/done.") hasDone: Boolean = false,
        @ToolParam(description = "Tags associated with the task.") tags: String = "",
        @ToolParam(description = "Belongs to date in milliseconds.") belongsToDate: Double = System.currentTimeMillis() + 0.0,
        @ToolParam(description = "Expiry time in milliseconds. Pass null if no expiry.") expiryTime: Double? = null
    ): String {
        try {
            val userId = getActiveUserId()
            Log.i(TAG, "TOOL CALL: createTask(taskName='$taskName', priority=$priority, userId='$userId')")

            if (userId.isBlank()) {
                val err = "Error: User is not authenticated. User ID is empty."
                Log.e(TAG, err)
                return err
            }

            val taskId = id.ifBlank { UUID.randomUUID().toString() }
            val dueAtLong = dueAt?.toLong()?.takeIf { it > 0L }
            val belongsToDateLong = if (belongsToDate > 0) belongsToDate.toLong() else System.currentTimeMillis()
            val expiryTimeLong = expiryTime?.toLong()?.takeIf { it > 0L }

            val entity = TaskEntity(
                id = taskId,
                taskName = taskName,
                userId = userId,
                dueAt = dueAtLong,
                type = type,
                priority = priority,
                hasDone = hasDone,
                tags = tags,
                updatedAt = System.currentTimeMillis(),
                belongsToDate = belongsToDateLong,
                expiryTime = expiryTimeLong,
                syncState = SYNC_STATE.TO_BE_CREATED
            )

            val created = runBlocking(Dispatchers.IO) {
                addTaskUseCase.execute(entity)
            }

            val response = "Task '${created.taskName}' created successfully with ID: ${created.id}."
            Log.d(TAG, "TOOL RESULT createTask: $response")
            return response
        } catch (e: Exception) {
            Log.e(TAG, "createTask error", e)
            return "Failed to create task: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Reads tasks scheduled for a specific date. Call this function when the user asks for tasks of a specific date or day.")
    fun readTask(
        @ToolParam(description = "Belongs to date timestamp in milliseconds. Pass 0 for today's tasks.") belongsToDate: Double = 0.0
    ): String {
        try {
            val userId = getActiveUserId()
            Log.i(TAG, "TOOL CALL: readTask(belongsToDate=$belongsToDate, userId='$userId')")

            if (userId.isBlank()) {
                val err = "Error: User is not authenticated. User ID is empty."
                Log.e(TAG, err)
                return err
            }

            val targetDate = if (belongsToDate > 0) belongsToDate.toLong() else System.currentTimeMillis()

            val tasks = runBlocking(Dispatchers.IO) {
                getTasksOfDateUseCase.execute(targetDate, userId).first()
            }

            val response = if (tasks.isEmpty()) {
                "No tasks found for specified date."
            } else {
                tasks.joinToString("\n") { formatTaskHumanely(it) }
            }

            Log.d(TAG, "TOOL RESULT readTask: $response")
            return response
        } catch (e: Exception) {
            Log.e(TAG, "readTask error", e)
            return "Failed to read tasks: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Reads all active and displayable tasks. Call this function when the user asks to view, show, or list tasks.")
    fun readAllTasks(): String {
        try {
            val userId = getActiveUserId()
            Log.i(TAG, "TOOL CALL: readAllTasks(userId='$userId')")

            if (userId.isBlank()) {
                val err = "Error: User is not authenticated. User ID is empty."
                Log.e(TAG, err)
                return err
            }

            val tasks = runBlocking(Dispatchers.IO) {
                loadAllTasksUseCase.executeDisplayable(userId).first()
            }

            val response = if (tasks.isEmpty()) {
                "No active tasks found."
            } else {
                tasks.joinToString("\n") { formatTaskHumanely(it) }
            }

            Log.d(TAG, "TOOL RESULT readAllTasks: $response")
            return response
        } catch (e: Exception) {
            Log.e(TAG, "readAllTasks error", e)
            return "Failed to read all tasks: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Updates an existing task's title/name, priority, status (hasDone), due date, or tags. Provide either id or taskName to identify the task to update.")
    fun updateTask(
        @ToolParam(description = "ID of the task to update (or empty if identifying by taskName).") id: String = "",
        @ToolParam(description = "Task title/name to identify or update.") taskName: String = "",
        @ToolParam(description = "Optional new title/name if renaming task.") newTaskName: String = "",
        @ToolParam(description = "Priority level: 0 = Low, 1 = Medium, 2 = High.") priority: Int = -1,
        @ToolParam(description = "Whether the task is completed/done. false as default") hasDone: Boolean? = null,
        @ToolParam(description = "Tags associated with the task.") tags: String = "",
        @ToolParam(description = "Due date timestamp in milliseconds. Pass 0 if no due date.") dueAt: Double = 0.0
    ): String {
        try {
            val userId = getActiveUserId()
            Log.i(TAG, "TOOL CALL: updateTask(id='$id', taskName='$taskName', newTaskName='$newTaskName')")

            if (userId.isBlank()) {
                val err = "Error: User is not authenticated. User ID is empty."
                Log.e(TAG, err)
                return err
            }

            if (id.isBlank() && taskName.isBlank()) {
                val err = "Error: Either task ID ('id') or task name ('taskName') must be provided to identify the task to update."
                Log.w(TAG, err)
                return err
            }

            val existingTasks = runBlocking(Dispatchers.IO) {
                loadAllTasksUseCase.executeDisplayable(userId).first()
            }

            val targetTask = existingTasks.find { task ->
                if (id.isNotBlank()) {
                    task.id == id
                } else {
                    task.taskName.equals(taskName, ignoreCase = true)
                }
            } ?: return "Error: Task not found with " + (if (id.isNotBlank()) "ID '$id'" else "name '$taskName'")

            val updatedName = when {
                newTaskName.isNotBlank() -> newTaskName
                id.isNotBlank() && taskName.isNotBlank() -> taskName
                else -> targetTask.taskName
            }

            val updatedPriority = if (priority in 0..2) priority else targetTask.priority
            val updatedHasDone = hasDone ?: targetTask.hasDone
            val updatedTags = if (tags.isNotBlank()) tags else targetTask.tags
            val updatedDueAt = if (dueAt > 0) dueAt.toLong() else targetTask.dueAt

            val updatedEntity = targetTask.copy(
                taskName = updatedName,
                priority = updatedPriority,
                hasDone = updatedHasDone,
                tags = updatedTags,
                dueAt = updatedDueAt,
                updatedAt = System.currentTimeMillis(),
                syncState = SYNC_STATE.UNSYNCED
            )

            val updated = runBlocking(Dispatchers.IO) {
                updateTaskUseCase.execute(updatedEntity)
            }

            val response = "Task '${updated.taskName}' (ID: ${updated.id}) updated successfully."
            Log.d(TAG, "TOOL RESULT updateTask: $response")
            return response
        } catch (e: Exception) {
            Log.e(TAG, "updateTask error", e)
            return "Failed to update task: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    @Tool(description = "Deletes a task by ID. Call this function when the user asks to delete or remove a task.")
    fun deleteTask(
        @ToolParam(description = "ID of the task to delete.") taskId: String
    ): String {
        try {
            val userId = getActiveUserId()
            Log.i(TAG, "TOOL CALL: deleteTask(taskId='$taskId')")

            if (userId.isBlank()) {
                val err = "Error: User is not authenticated. User ID is empty."
                Log.e(TAG, err)
                return err
            }

            val entity = TaskEntity(
                id = taskId,
                taskName = "",
                userId = userId,
                dueAt = null,
                type = 2,
                priority = 1,
                hasDone = false,
                tags = "",
                updatedAt = System.currentTimeMillis(),
                syncState = SYNC_STATE.TO_BE_DELETED
            )

            runBlocking(Dispatchers.IO) {
                deleteTaskUseCase.execute(entity)
            }

            val response = "Task $taskId deleted successfully."
            Log.d(TAG, "TOOL RESULT deleteTask: $response")
            return response
        } catch (e: Exception) {
            Log.e(TAG, "deleteTask error", e)
            return "Failed to delete task: ${e.localizedMessage ?: "Unknown error"}"
        }
    }
}
