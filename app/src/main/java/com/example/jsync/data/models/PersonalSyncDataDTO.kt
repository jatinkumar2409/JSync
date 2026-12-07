package com.example.jsync.data.models

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class PersonalSyncDataDTO(
    val tasks: List<TaskDTO> = emptyList(),
    @JsonNames("task_completions", "taskCompletions")
    val taskCompletions: List<TaskCompletionDTO> = emptyList(),
    @JsonNames("max_seq", "maxSeq")
    val maxSeq: Long = 0L
)
