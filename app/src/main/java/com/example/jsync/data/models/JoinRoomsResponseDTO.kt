package com.example.jsync.data.models

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class RoomMemberWithUserInfoDTO(
    @SerialName("room_member_info")
    val roomMemberInfo: TaskRoomMemberDTO,
    @SerialName("user_info")
    val userInfo: UserSchemaDTO? = null
)


@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class JoinRoomsResponseDTO(
    @SerialName("room_info")
    val roomInfo: TaskRoomDTO,
    val members: List<RoomMemberWithUserInfoDTO> = emptyList(),
    val tasks: List<JoinRoomTaskItemDTO> = emptyList(),
    @JsonNames("taskCompletions", "task_completions")
    val taskCompletions: List<JoinRoomTaskCompletionItemDTO> = emptyList(),
    @JsonNames("taskAssignees", "task_assignees")
    val taskAssignees: List<JoinRoomTaskAssigneeItemDTO> = emptyList()
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class JoinRoomTaskItemDTO(
    val id: String,
    @JsonNames("roomId", "taskRoomId")
    val taskRoomId: String = "",
    val taskName: String = "",
    val context: String = "",
    @JsonNames("createdBy", "creatorId")
    val creatorId: String = "",
    val dueAt: Long? = null,
    val type: Int = 1,
    val priority: Int = 1,
    val hasDone: Boolean = false,
    val tags: String = "",
    val updatedAt: Long = 0L,
    val belongsToDate: Long = 0L,
    val expiryTime: Long? = null,
    val version: Long = 1L,
    val isDeleted: Boolean = false
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class JoinRoomTaskCompletionItemDTO(
    val id: String,
    @JsonNames("taskId", "taskForRoomId")
    val taskForRoomId: String = "",
    val taskRoomId: String = "",
    val completedBy: String = "",
    val completionDate: Long = 0L,
    val version: Long = 1L,
    val isDeleted: Boolean = false
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class JoinRoomTaskAssigneeItemDTO(
    val id: String = "",
    @JsonNames("roomId", "taskRoomId")
    val taskRoomId: String = "",
    val taskForRoomId: String = "",
    val assigneeId: String = "",
    @JsonNames("assignerId", "assignedBy")
    val assignedBy: String = "",
    @JsonNames("assignedAt", "createdAt")
    val createdAt: Long = 0L,
    val version: Long = 1L
)
