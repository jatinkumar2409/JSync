package com.example.jsync.data.models

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class TaskCompletionDTO(
    val id: String = "",
    @JsonNames("task_id", "taskId")
    val taskId: String = "",
    @JsonNames("completion_date", "completionDate")
    val completionDate: Long = 0L,
    val version: Long = 1L,
    @JsonNames("is_deleted", "isDeleted")
    val isDeleted: Boolean = false
)
