package com.example.jsync.data.models

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class UnifiedSyncDataDTO(
    @JsonNames("personalData", "personal_data")
    val personalData: PersonalSyncDataDTO = PersonalSyncDataDTO(),
    @JsonNames("roomData", "room_data")
    val roomData: RoomSyncDataDTO = RoomSyncDataDTO(),
    @JsonNames("maxSeq", "max_seq")
    val maxSeq: Long = 0L
)
