package com.example.jsync.data.models

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class RoomSyncDataDTO(
    val rooms: List<TaskRoomDTO> = emptyList(),
    @JsonNames("tasks_for_room", "tasksForRoom")
    val tasksForRoom: List<TaskForRoomDTO> = emptyList(),
    @JsonNames("task_completions_for_room", "taskCompletionsForRoom")
    val taskCompletionsForRoom: List<TaskCompletionForRoomDTO> = emptyList(),
    @JsonNames("room_members", "roomMembers")
    val roomMembers: List<RoomMemberWithUserInfoDTO> = emptyList(),
    @JsonNames("task_assignments", "taskAssignments")
    val taskAssignments: List<TaskForRoomAssigneeDTO> = emptyList(),
    @JsonNames("task_discussion_messages", "taskDiscussionMessages")
    val taskDiscussionMessages: List<TaskForRoomDiscussionMessageDTO> = emptyList(),
    @JsonNames("max_seq", "maxSeq")
    val maxSeq: Long = 0L
)
