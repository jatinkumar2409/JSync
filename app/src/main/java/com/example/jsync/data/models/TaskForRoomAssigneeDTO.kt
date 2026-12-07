package com.example.jsync.data.models

import kotlinx.serialization.Serializable

@Serializable
data class TaskForRoomAssigneeDTO(
    val id: String = "",
    val taskRoomId: String = "",
    val taskForRoomId: String = "",
    val assigneeId: String = "",
    val assignedBy: String = "",
    val createdAt: Long = 0L,
    val version: Long = 1L
)
