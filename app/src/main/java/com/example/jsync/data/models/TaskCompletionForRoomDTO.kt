package com.example.jsync.data.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TaskCompletionForRoomDTO(
    @SerialName("taskId")
    val taskForRoomId: String,
    val completionDate: Long = 0L,
    val completedBy: String = "",
    val isDeleted: Boolean = false,
    val version: Long = 1L
)
