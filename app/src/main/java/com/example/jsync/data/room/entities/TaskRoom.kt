package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "taskRooms",
    indices = [Index(value = ["id"], unique = true)]
)
data class TaskRoom(
    @PrimaryKey(autoGenerate = false)
    val id: String,
    val creatorId: String,
    val title: String,
    val password: String = "",
    val updatedAt: Long = 0L,
    val createdAt: Long = 0L,
    val version: Long = 1L,
    val isDeleted: Boolean = false,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
)
