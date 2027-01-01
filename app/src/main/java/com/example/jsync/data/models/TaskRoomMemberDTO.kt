package com.example.jsync.data.models

import kotlinx.serialization.Serializable

@Serializable
data class TaskRoomMemberDTO(
    val memberId: String,
    val taskRoomId: String,
    val isAdmin: Boolean = false,
    val version: Long = 1L,
    val removedOn: Long? = null,
    val joinedAt: Long
)
