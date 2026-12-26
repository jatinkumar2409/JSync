package com.example.jsync.data.models

import kotlinx.serialization.Serializable

@Serializable
data class TaskForRoomAssigneeDTO(
    val roomId: String,
    val taskForRoomId: String,
    val assigneeId: String,
    val assignerId: String,
    val assignedAt: Long,
    val version: Long = 1L
)
