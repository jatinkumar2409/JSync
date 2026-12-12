package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "roomUsers",
    indices = [Index(value = ["userId"], unique = true)]
)
data class RoomUser(
    @PrimaryKey(autoGenerate = false)
    val userId: String,
    val name: String,
    val email: String,
    val password: String = "",
    val profile: String? = null,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
)
