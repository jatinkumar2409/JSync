package com.example.jsync.data.models

import kotlinx.serialization.Serializable

@Serializable
data class TaskCompletionForRoomDTO(
    val id: String,
    val taskRoomId: String,
    val taskForRoomId: String,
    val completedBy: String = "",
    val completionDate: Long = 0L,
    val version: Long = 1L,
    val isDeleted: Boolean = false
)
