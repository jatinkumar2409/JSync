package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "taskForRoomDiscussionMessages",
    foreignKeys = [
        ForeignKey(
            entity = TaskForRoom::class,
            parentColumns = ["id"],
            childColumns = ["taskForRoomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["id"], unique = true),
        Index(value = ["taskForRoomId"]),
        Index(value = ["memberId"])
    ]
)
data class TaskForRoomDiscussionMessage(
    @PrimaryKey(autoGenerate = false)
    val id: String,
    val taskForRoomId: String,
    val memberId: String,
    val message: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val version: Long = 1L,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED,
    val hasRead: Boolean = false
)
