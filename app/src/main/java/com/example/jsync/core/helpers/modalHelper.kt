package com.example.jsync.core.helpers

import com.example.jsync.data.models.JoinRoomTaskCompletionItemDTO
import com.example.jsync.data.models.JoinRoomTaskItemDTO
import com.example.jsync.data.models.TaskCompletionDTO
import com.example.jsync.data.models.TaskCompletionForRoomDTO
import com.example.jsync.data.models.TaskDTO
import com.example.jsync.data.models.TaskForRoomAssigneeDTO
import com.example.jsync.data.models.TaskForUi
import com.example.jsync.data.models.TaskRoomMemberDTO
import com.example.jsync.data.models.UserSchemaDTO
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.data.room.entities.TaskRoomMember

fun TaskEntity.toTaskDto() = TaskDTO(
    id = this.id,
    taskName = this.taskName,
    userId = this.userId,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    belongsToDate = this.belongsToDate,
    color = this.color,
    version = this.version,
    updatedAt = this.updatedAt
)

fun TaskDTO.toTaskEntity(syncState : SYNC_STATE = SYNC_STATE.SYNCED) = TaskEntity(
    id = this.id,
    taskName = this.taskName,
    userId = this.userId,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    updatedAt = this.updatedAt,
    belongsToDate = belongsToDate,
    color = this.color,
    version = this.version,
    syncState = syncState
)

fun TaskDTO.toTaskForUi() = TaskForUi(
    id = this.id,
    taskName = this.taskName,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    color = this.color
)

fun TaskEntity.toTaskForUi() = TaskForUi(
    id = this.id,
    taskName = this.taskName,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    syncState = this.syncState,
    color = this.color
)

fun com.example.jsync.data.room.entities.TaskForRoom.toTaskForUi(syncState: SYNC_STATE = this.syncState) = com.example.jsync.data.models.TaskForUi(
    id = this.id,
    taskName = this.taskName,
    context = this.context,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    syncState = syncState,
    color = this.color
)

fun TaskCompletion.toTaskCompletionDto() = TaskCompletionDTO(
    id = this.taskId,
    taskId = this.taskId,
    completionDate = this.completionDate,
    version = this.version
)

fun TaskCompletionDTO.toTaskCompletion(syncState: SYNC_STATE = SYNC_STATE.SYNCED) = TaskCompletion(
    taskId = this.taskId,
    completionDate = this.completionDate,
    version = this.version,
    syncState = syncState
)

fun com.example.jsync.data.room.entities.TaskRoom.toTaskRoomDto() = com.example.jsync.data.models.TaskRoomDTO(
    id = this.id,
    creatorId = this.creatorId,
    title = this.title,
    password = this.password,
    updatedAt = this.updatedAt,
    createdAt = this.createdAt,
    version = this.version,
    isDeleted = this.isDeleted
)

fun com.example.jsync.data.models.TaskRoomDTO.toTaskRoom(syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.TaskRoom(
    id = this.id,
    creatorId = this.creatorId,
    title = this.title,
    password = this.password,
    updatedAt = this.updatedAt,
    createdAt = this.createdAt,
    version = this.version,
    isDeleted = this.isDeleted,
    syncState = syncState
)

fun com.example.jsync.data.room.entities.TaskForRoom.toTaskForRoomDto() = com.example.jsync.data.models.TaskForRoomDTO(
    id = this.id,
    taskRoomId = this.taskRoomId,
    taskName = this.taskName,
    context = this.context,
    creatorId = this.creatorId,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    updatedAt = this.updatedAt,
    belongsToDate = this.belongsToDate,
    color = this.color,
    version = this.version,
    isDeleted = this.isDeleted
)

fun com.example.jsync.data.models.TaskForRoomDTO.toTaskForRoom(
    syncState: SYNC_STATE = SYNC_STATE.SYNCED,
    hasRead: Boolean = false
) = com.example.jsync.data.room.entities.TaskForRoom(
    id = this.id,
    taskRoomId = this.taskRoomId,
    taskName = this.taskName,
    context = this.context,
    creatorId = this.creatorId,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    updatedAt = this.updatedAt,
    belongsToDate = this.belongsToDate,
    color = this.color,
    version = this.version,
    isDeleted = this.isDeleted,
    syncState = syncState,
    hasRead = hasRead
)

fun com.example.jsync.data.room.entities.TaskCompletionForRoom.toTaskCompletionForRoomDto() = com.example.jsync.data.models.TaskCompletionForRoomDTO(
    taskForRoomId = this.taskForRoomId,
    completedBy = this.completedBy,
    completionDate = this.completionDate,
    version = this.version,
    isDeleted = this.isDeleted
)

fun TaskCompletionForRoomDTO.toTaskCompletionForRoom(syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.TaskCompletionForRoom(
    taskForRoomId = this.taskForRoomId,
    completedBy = this.completedBy,
    completionDate = this.completionDate,
    version = this.version,
    isDeleted = this.isDeleted,
    syncState = syncState
)

fun TaskAssigneeForRoom.toTaskForRoomAssigneeDto() = com.example.jsync.data.models.TaskForRoomAssigneeDTO(
    roomId = this.taskRoomId,
    taskForRoomId = this.taskForRoomId,
    assigneeId = this.assigneeId,
    assignerId = this.assignedBy,
    assignedAt = this.createdAt,
    version = this.version
)

fun TaskForRoom.toTaskDto() = com.example.jsync.data.models.TaskDTO(
    id = this.id,
    taskName = this.taskName,
    userId = this.creatorId,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    belongsToDate = this.belongsToDate,
    color = this.color,
    version = this.version,
    updatedAt = this.updatedAt
)

fun TaskCompletionForRoom.toTaskCompletionDto() = com.example.jsync.data.models.TaskCompletionDTO(
    id = this.taskForRoomId,
    taskId = this.taskForRoomId,
    completionDate = this.completionDate,
    version = this.version
)

fun TaskForRoomAssigneeDTO.toTaskAssigneeForRoom(syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.TaskAssigneeForRoom(
    taskRoomId = this.roomId,
    taskForRoomId = this.taskForRoomId,
    assigneeId = this.assigneeId,
    assignedBy = this.assignerId,
    createdAt = this.assignedAt,
    version = this.version,
    syncState = syncState
)

fun TaskRoomMember.toTaskRoomMemberDto() = com.example.jsync.data.models.TaskRoomMemberDTO(
    memberId = this.memberId,
    taskRoomId = this.taskRoomId,
    isAdmin = this.isAdmin,
    version = this.version,
    removedOn = this.removedOn,
    joinedAt = this.joinedAt
)

fun TaskRoomMemberDTO.toTaskRoomMember(syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.TaskRoomMember(
    memberId = this.memberId,
    taskRoomId = this.taskRoomId,
    isAdmin = this.isAdmin,
    version = this.version,
    removedOn = this.removedOn,
    joinedAt = this.joinedAt,
    syncState = syncState
)

fun UserSchemaDTO.toRoomUser(syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.RoomUser(
    userId = this.id,
    name = this.name,
    email = this.email,
    password = "",
    profile = this.profile,
    syncState = syncState
)

fun JoinRoomTaskItemDTO.toTaskForRoom(
    roomId: String,
    syncState: SYNC_STATE = SYNC_STATE.SYNCED,
    hasRead: Boolean = false
) = com.example.jsync.data.room.entities.TaskForRoom(
    id = this.id,
    taskRoomId = this.taskRoomId.ifBlank { roomId },
    taskName = this.taskName,
    context = this.context,
    creatorId = this.creatorId,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    updatedAt = this.updatedAt,
    belongsToDate = this.belongsToDate,
    color = this.color,
    version = this.version,
    isDeleted = this.isDeleted,
    syncState = syncState,
    hasRead = hasRead
)

fun JoinRoomTaskCompletionItemDTO.toTaskCompletionForRoom(roomId: String, syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.TaskCompletionForRoom(
    taskForRoomId = this.taskForRoomId,
    completedBy = this.completedBy,
    completionDate = this.completionDate,
    version = this.version,
    isDeleted = this.isDeleted,
    syncState = syncState
)

fun com.example.jsync.data.models.JoinRoomTaskAssigneeItemDTO.toTaskAssigneeForRoom(roomId: String, syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.TaskAssigneeForRoom(
    taskRoomId = this.taskRoomId.ifBlank { roomId },
    taskForRoomId = this.taskForRoomId,
    assigneeId = this.assigneeId,
    assignedBy = this.assignedBy,
    createdAt = this.createdAt,
    version = this.version,
    syncState = syncState
)

fun com.example.jsync.data.models.TaskRoomSettingsDTO.toTaskRoomSettings(taskRoomId: String, syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.TaskRoomSettings(
    taskRoomId = taskRoomId,
    allowMembersToCreateTasks = this.allowMembersToCreateTasks,
    allowMembersToAssignTasks = this.allowMembersToAssignTasks,
    version = this.version,
    syncState = syncState
)

fun com.example.jsync.data.room.entities.TaskRoomSettings.toTaskRoomSettingsDto() = com.example.jsync.data.models.TaskRoomSettingsDTO(
    allowMembersToCreateTasks = this.allowMembersToCreateTasks,
    allowMembersToAssignTasks = this.allowMembersToAssignTasks,
    version = this.version
)

fun com.example.jsync.data.room.entities.TaskRoom.toAddTaskRoomDto() = com.example.jsync.data.models.AddTaskRoomDTO(
    id = this.id,
    creatorId = this.creatorId,
    title = this.title,
    password = this.password,
    updatedAt = this.updatedAt,
    createdAt = this.createdAt,
    version = this.version,
    isDeleted = this.isDeleted
)

fun com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage.toTaskForRoomDiscussionMessageDto() = com.example.jsync.data.models.TaskForRoomDiscussionMessageDTO(
    id = this.id,
    taskForRoomId = this.taskForRoomId,
    memberId = this.memberId,
    message = this.message,
    createdAt = this.createdAt,
    updatedAt = this.updatedAt,
    isDeleted = this.isDeleted,
    version = this.version
)

fun com.example.jsync.data.models.TaskForRoomDiscussionMessageDTO.toTaskForRoomDiscussionMessage(
    syncState: SYNC_STATE = SYNC_STATE.SYNCED,
    hasRead: Boolean = false
) = com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage(
    id = this.id,
    taskForRoomId = this.taskForRoomId,
    memberId = this.memberId,
    message = this.message,
    createdAt = this.createdAt,
    updatedAt = this.updatedAt,
    isDeleted = this.isDeleted,
    version = this.version,
    syncState = syncState,
    hasRead = hasRead
)

/**
 * Computes the next local version for an entity update or deletion:
 * - If [syncState] is [SYNC_STATE.SYNCED], increments [currentVersion] by 1.
 * - Otherwise preserves [currentVersion] (minimum 1L) so multiple offline edits
 *   count as a single version increment on the server.
 */
fun nextLocalVersion(
    syncState: SYNC_STATE,
    currentVersion: Long
): Long {
    val safeVersion = if (currentVersion > 0L) currentVersion else 1L
    return if (syncState == SYNC_STATE.SYNCED) safeVersion + 1L else safeVersion
}

fun buildTaskForRoom(
    id: String = "",
    taskRoomId: String,
    taskName: String,
    context: String = "",
    creatorId: String,
    dueAt: Long? = null,
    type: Int = 1,
    priority: Int = 1,
    hasDone: Boolean = false,
    tags: String = "",
    belongsToDate: Long = System.currentTimeMillis(),
    color: Int = 0,
    version: Long = 1L
): com.example.jsync.data.room.entities.TaskForRoom {
    val taskId = id.ifBlank { java.util.UUID.randomUUID().toString() }
    val now = System.currentTimeMillis()
    val finalBelongsDate = if (now >= timeHelper.getEndOfDay(belongsToDate)) now else belongsToDate

    return com.example.jsync.data.room.entities.TaskForRoom(
        id = taskId,
        taskRoomId = taskRoomId,
        taskName = taskName,
        context = context,
        creatorId = creatorId,
        dueAt = dueAt,
        type = type,
        priority = priority,
        hasDone = hasDone,
        tags = tags,
        updatedAt = now,
        belongsToDate = finalBelongsDate,
        color = color,
        version = version,
        isDeleted = false,
        syncState = SYNC_STATE.TO_BE_CREATED
    )
}

fun buildAssigneeEntity(
    taskRoomId: String,
    taskForRoomId: String,
    assigneeId: String,
    assignedBy: String
): com.example.jsync.data.room.entities.TaskAssigneeForRoom {
    return com.example.jsync.data.room.entities.TaskAssigneeForRoom(
        taskRoomId = taskRoomId,
        taskForRoomId = taskForRoomId,
        assigneeId = assigneeId,
        assignedBy = assignedBy,
        createdAt = System.currentTimeMillis(),
        version = 1L,
        syncState = SYNC_STATE.TO_BE_CREATED
    )
}
