package com.example.jsync.data.models

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("type")
sealed interface WebsocketMessage

@Serializable
@SerialName("task")
data class TaskMessage(
    val task: TaskDTO
) : WebsocketMessage

@Serializable
@SerialName("update_task")
data class UpdateTaskMessage(
    val task: TaskDTO
) : WebsocketMessage

@Serializable
@SerialName("delete_task")
data class DeleteTaskMessage(
    val task: TaskDTO
) : WebsocketMessage

@Serializable
@SerialName("task_completion")
data class TaskCompletionMessage(
    val taskCompletion: TaskCompletionDTO
) : WebsocketMessage

@Serializable
@SerialName("delete_task_completion")
data class DeleteTaskCompletionMessage(
    val taskCompletion: TaskCompletionDTO
) : WebsocketMessage

@Serializable
@SerialName("add_task_for_room")
data class AddTaskForRoomMessage(
    val taskRoomId: String,
    val task: TaskForRoomDTO
) : WebsocketMessage

@Serializable
@SerialName("update_task_for_room")
data class UpdateTaskForRoomMessage(
    val taskRoomId: String,
    val task: TaskForRoomDTO
) : WebsocketMessage

@Serializable
@SerialName("delete_task_for_room")
data class DeleteTaskForRoomMessage(
    val taskRoomId: String,
    val task: TaskForRoomDTO
) : WebsocketMessage

@Serializable
@SerialName("add_task_completion_for_room")
data class AddTaskCompletionForRoomMessage(
    val taskRoomId: String,
    val taskCompletion: TaskCompletionForRoomDTO
) : WebsocketMessage

@Serializable
@SerialName("delete_task_completion_for_room")
data class DeleteTaskCompletionForRoomMessage(
    val taskRoomId: String,
    val taskCompletion: TaskCompletionForRoomDTO
) : WebsocketMessage

@Serializable
@SerialName("assign_task")
data class AssignTaskMessage(
    val taskRoomId: String,
    val assignment: TaskForRoomAssigneeDTO
) : WebsocketMessage

@Serializable
@SerialName("unassign_task")
data class UnassignTaskMessage(
    val taskRoomId: String,
    val roomId: String = "",
    val taskForRoomId: String,
    val assigneeId: String
) : WebsocketMessage

@Serializable
@SerialName("join_member")
data class JoinMemberMessage(
    val taskRoomId: String,
    val member: TaskRoomMemberDTO,
    val user: UserSchemaDTO? = null
) : WebsocketMessage

@Serializable
@SerialName("remove_member")
data class RemoveMemberMessage(
    val taskRoomId: String,
    val member: TaskRoomMemberDTO
) : WebsocketMessage

@Serializable
@SerialName("add_member_to_room")
data class AddMemberToRoomMessage(
    val taskRoomId: String = "",
    val member: TaskRoomMemberDTO,
    val user: UserSchemaDTO? = null
) : WebsocketMessage

@Serializable
@SerialName("remove_member_from_room")
data class RemoveMemberFromRoomMessage(
    val taskRoomId: String = "",
    val member: TaskRoomMemberDTO
) : WebsocketMessage

@Serializable
@SerialName("update_room")
data class UpdateRoomMessage(
    val taskRoomId: String = "",
    val room: TaskRoomDTO
) : WebsocketMessage

@Serializable
@SerialName("error")
data class ErrorMessage(
    val error: String
) : WebsocketMessage

@Serializable
@SerialName("error_for_task")
data class ErrorForTaskMessage(
    val error: String? = null,
    val task: TaskDTO? = null
) : WebsocketMessage

@Serializable
@SerialName("error_for_update_task")
data class ErrorForUpdateTaskMessage(
    val error: String? = null,
    val task: TaskDTO? = null
) : WebsocketMessage

@Serializable
@SerialName("error_for_delete_task")
data class ErrorForDeleteTaskMessage(
    val error: String? = null,
    val task: TaskDTO? = null
) : WebsocketMessage

@Serializable
@SerialName("error_for_task_completion")
data class ErrorForTaskCompletionMessage(
    val error: String? = null,
    val taskCompletion: TaskCompletionDTO? = null
) : WebsocketMessage

@Serializable
@SerialName("ping")
data object PingMessage : WebsocketMessage

@Serializable
@SerialName("pong")
data object PongMessage : WebsocketMessage

@Serializable
@SerialName("add_task_for_room_discussion_message")
data class AddTaskForRoomDiscussionMessageMessage(
    val taskRoomId: String,
    val discussionMessage: TaskForRoomDiscussionMessageDTO,
    val excludeIds: List<String>? = null
) : WebsocketMessage

@Serializable
@SerialName("update_task_for_room_discussion_message")
data class UpdateTaskForRoomDiscussionMessageMessage(
    val taskRoomId: String,
    val discussionMessage: TaskForRoomDiscussionMessageDTO,
    val excludeIds: List<String>? = null
) : WebsocketMessage

@Serializable
@SerialName("delete_task_for_room_discussion_message")
data class DeleteTaskForRoomDiscussionMessageMessage(
    val taskRoomId: String,
    val discussionMessage: TaskForRoomDiscussionMessageDTO,
    val excludeIds: List<String>? = null
) : WebsocketMessage
