package com.example.jsync.data.models

import kotlinx.serialization.Serializable

@Serializable
data class TaskForRoomDTO(
    val id: String,
    val taskRoomId: String,
    val taskName: String,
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
    val isDeleted: Boolean = false
)
