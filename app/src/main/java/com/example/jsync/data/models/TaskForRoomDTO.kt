package com.example.jsync.data.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TaskForRoomDTO(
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
    val color: Int = 0,
    val version: Long = 1L,
    val isDeleted: Boolean = false
)
