package com.example.jsync.core.tools

import android.util.Log
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.data.room.entities.TaskRoomMember
import com.example.jsync.data.room.entities.TaskRoomSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

class TaskRoomTools(
    private val dataStore: prefDatastore
) {
    companion object {
        private const val TAG = "TaskRoomTools"
    }

    var currentUserId: String = ""
    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        scope.launch {
            try {
                dataStore.userId.collect { id ->
                    currentUserId = id ?: ""
                    Log.d(TAG, "Updated currentUserId: '$currentUserId'")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error collecting userId", e)
            }
        }
    }

    fun isUserCreator(room: TaskRoom?, userId: String = currentUserId): Boolean {
        if (room == null || userId.isBlank()) return false
        return room.creatorId == userId
    }

    fun canUserAddTask(
        room: TaskRoom?,
        member: TaskRoomMember?,
        settings: TaskRoomSettings?,
        userId: String = currentUserId
    ): Boolean {
        if (room == null) return false
        if (isUserCreator(room, userId)) return true
        if (member?.isAdmin == true) return true
        return settings?.allowMembersToCreateTasks ?: false
    }

    fun canUserAssignTask(
        room: TaskRoom?,
        member: TaskRoomMember?,
        settings: TaskRoomSettings?,
        userId: String = currentUserId
    ): Boolean {
        if (room == null) return false
        if (isUserCreator(room, userId)) return true
        if (member?.isAdmin == true) return true
        return settings?.allowMembersToAssignTasks ?: false
    }

    fun buildTaskForRoom(
        id: String = "",
        taskRoomId: String,
        taskName: String,
        context: String = "",
        creatorId: String = currentUserId,
        dueAt: Long? = null,
        type: Int = 1,
        priority: Int = 1,
        hasDone: Boolean = false,
        tags: String = "",
        belongsToDate: Long = System.currentTimeMillis(),
        version: Long = 1L
    ): TaskForRoom {
        val taskId = id.ifBlank { UUID.randomUUID().toString() }
        val finalBelongsDate = if (System.currentTimeMillis() >= timeHelper.getEndOfDay(belongsToDate)) System.currentTimeMillis() else belongsToDate
        val expiry = if (type == 0) timeHelper.getEndOfDay(System.currentTimeMillis()) else null

        return TaskForRoom(
            id = taskId,
            taskRoomId = taskRoomId,
            taskName = taskName,
            context = context,
            creatorId = creatorId.ifBlank { currentUserId },
            dueAt = dueAt,
            type = type,
            priority = priority,
            hasDone = hasDone,
            tags = tags,
            updatedAt = System.currentTimeMillis(),
            belongsToDate = finalBelongsDate,
            expiryTime = expiry,
            version = version,
            isDeleted = false,
            syncState = SYNC_STATE.TO_BE_CREATED
        )
    }

    fun buildAssigneeEntity(
        taskRoomId: String,
        taskForRoomId: String,
        assigneeId: String,
        assignedBy: String = currentUserId
    ): TaskAssigneeForRoom {
        return TaskAssigneeForRoom(
            taskRoomId = taskRoomId,
            taskForRoomId = taskForRoomId,
            assigneeId = assigneeId,
            assignedBy = assignedBy.ifBlank { currentUserId },
            createdAt = System.currentTimeMillis(),
            version = 1L,
            syncState = SYNC_STATE.TO_BE_CREATED
        )
    }
}
