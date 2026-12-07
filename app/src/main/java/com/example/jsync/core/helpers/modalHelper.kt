package com.example.jsync.core.helpers

import com.example.jsync.data.models.TaskCompletionDTO
import com.example.jsync.data.models.TaskDTO
import com.example.jsync.data.models.TaskForUi
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.room.entities.TaskEntity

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
    expiryTime = this.expiryTime,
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
    expiryTime = this.expiryTime,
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
    tags = this.tags
)

fun TaskEntity.toTaskForUi() = TaskForUi(
    id = this.id,
    taskName = this.taskName,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    syncState = this.syncState
)

fun TaskCompletion.toTaskCompletionDto() = TaskCompletionDTO(
    id = this.id,
    taskId = this.taskId,
    completionDate = this.completionDate,
    version = this.version
)

fun TaskCompletionDTO.toTaskCompletion(syncState: SYNC_STATE = SYNC_STATE.SYNCED) = TaskCompletion(
    id = this.id,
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
    creatorId = this.creatorId,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    updatedAt = this.updatedAt,
    belongsToDate = this.belongsToDate,
    expiryTime = this.expiryTime,
    version = this.version,
    isDeleted = this.isDeleted
)

fun com.example.jsync.data.models.TaskForRoomDTO.toTaskForRoom(syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.TaskForRoom(
    id = this.id,
    taskRoomId = this.taskRoomId,
    taskName = this.taskName,
    creatorId = this.creatorId,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    updatedAt = this.updatedAt,
    belongsToDate = this.belongsToDate,
    expiryTime = this.expiryTime,
    version = this.version,
    isDeleted = this.isDeleted,
    syncState = syncState
)

fun com.example.jsync.data.room.entities.TaskCompletionForRoom.toTaskCompletionForRoomDto() = com.example.jsync.data.models.TaskCompletionForRoomDTO(
    id = this.id,
    taskRoomId = this.taskRoomId,
    taskForRoomId = this.taskForRoomId,
    completedBy = this.completedBy,
    completionDate = this.completionDate,
    version = this.version,
    isDeleted = this.isDeleted
)

fun com.example.jsync.data.models.TaskCompletionForRoomDTO.toTaskCompletionForRoom(syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.TaskCompletionForRoom(
    id = this.id,
    taskRoomId = this.taskRoomId,
    taskForRoomId = this.taskForRoomId,
    completedBy = this.completedBy,
    completionDate = this.completionDate,
    version = this.version,
    isDeleted = this.isDeleted,
    syncState = syncState
)

fun com.example.jsync.data.room.entities.TaskAssigneeForRoom.toTaskForRoomAssigneeDto() = com.example.jsync.data.models.TaskForRoomAssigneeDTO(
    id = this.id,
    taskRoomId = this.taskRoomId,
    taskForRoomId = this.taskForRoomId,
    assigneeId = this.assigneeId,
    assignedBy = this.assignedBy,
    createdAt = this.createdAt,
    version = this.version
)

fun com.example.jsync.data.room.entities.TaskForRoom.toTaskDto() = com.example.jsync.data.models.TaskDTO(
    id = this.id,
    taskName = this.taskName,
    userId = this.creatorId,
    dueAt = this.dueAt,
    type = this.type,
    priority = this.priority,
    hasDone = this.hasDone,
    tags = this.tags,
    belongsToDate = this.belongsToDate,
    expiryTime = this.expiryTime,
    version = this.version,
    updatedAt = this.updatedAt
)

fun com.example.jsync.data.room.entities.TaskCompletionForRoom.toTaskCompletionDto() = com.example.jsync.data.models.TaskCompletionDTO(
    id = this.id,
    taskId = this.taskForRoomId,
    completionDate = this.completionDate,
    version = this.version
)

fun com.example.jsync.data.models.TaskForRoomAssigneeDTO.toTaskAssigneeForRoom(syncState: SYNC_STATE = SYNC_STATE.SYNCED) = com.example.jsync.data.room.entities.TaskAssigneeForRoom(
    id = this.id,
    taskRoomId = this.taskRoomId,
    taskForRoomId = this.taskForRoomId,
    assigneeId = this.assigneeId,
    assignedBy = this.assignedBy,
    createdAt = this.createdAt,
    version = this.version,
    syncState = syncState
)
