package com.example.jsync.data.models

import kotlinx.serialization.Serializable

@Serializable
data class TaskRoomSettingsDTO(
    val allowMembersToCreateTasks: Boolean = false,
    val allowMembersToAssignTasks: Boolean = false,
    val version: Long = 1L
)

@Serializable
data class TaskRoomDTO(
    val id: String,
    val creatorId: String,
    val title: String,
    val password: String,
    val updatedAt: Long = 0L,
    val createdAt: Long = 0L,
    val version: Long = 1L,
    val isDeleted: Boolean = false,
    val settings: TaskRoomSettingsDTO? = null
)
