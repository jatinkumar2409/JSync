package com.example.jsync.data.models

import kotlinx.serialization.Serializable

@Serializable
data class JoinTaskRoomDTO(
    val roomId: String,
    val password: String
)
