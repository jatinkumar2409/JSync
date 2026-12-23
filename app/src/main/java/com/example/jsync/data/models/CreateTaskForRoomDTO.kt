package com.example.jsync.data.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CreateTaskForRoomDTO(
    val id: String,
    @SerialName("roomId")
    val taskRoomId: String,
    val taskName: String,
    val context: String = "",
    @SerialName("createdBy")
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
    val taskAssignees: List<TaskForRoomAssigneeDTO> = emptyList()
)

fun TaskForRoomDTO.toCreateTaskForRoomDto(
    taskAssignees: List<TaskForRoomAssigneeDTO> = emptyList()
) = CreateTaskForRoomDTO(
    id = id,
    taskRoomId = taskRoomId,
    taskName = taskName,
    context = context,
    creatorId = creatorId,
    dueAt = dueAt,
    type = type,
    priority = priority,
    hasDone = hasDone,
    tags = tags,
    updatedAt = updatedAt,
    belongsToDate = belongsToDate,
    expiryTime = expiryTime,
    version = version,
    isDeleted = isDeleted,
    taskAssignees = taskAssignees
)
