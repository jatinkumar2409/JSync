package com.example.jsync.domain.tasksForRoom.repos

import com.example.jsync.data.models.ReportDiscussionMessageResponse
import com.example.jsync.data.models.TaskForRoomDiscussionMessageDTO

interface TaskForRoomDiscussionMessageRepository {
    suspend fun addTaskForRoomDiscussionMessage(dto: TaskForRoomDiscussionMessageDTO): Result<Boolean>
    suspend fun updateTaskForRoomDiscussionMessage(dto: TaskForRoomDiscussionMessageDTO): Result<Boolean>
    suspend fun deleteTaskForRoomDiscussionMessage(id: String, version: Long): Result<Boolean>
    suspend fun reportDiscussionMessage(messageId: String): Result<ReportDiscussionMessageResponse>
}
