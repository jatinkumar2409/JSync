package com.example.jsync.data.models

import kotlinx.serialization.Serializable

@Serializable
data class TaskForRoomDiscussionMessageDTO(
    val id: String,
    val taskForRoomId: String,
    val memberId: String,
    val message: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val version: Long = 1L
)

@Serializable
data class ReportDiscussionMessageResponse(
    val success: Boolean,
    val messageId: String,
    val reportCount: Int
)
