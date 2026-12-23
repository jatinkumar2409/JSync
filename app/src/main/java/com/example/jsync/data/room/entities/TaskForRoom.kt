package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "taskForRooms",
    foreignKeys = [
        ForeignKey(
            entity = TaskRoom::class,
            parentColumns = ["id"],
            childColumns = ["taskRoomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["id"], unique = true),
        Index(value = ["taskRoomId"])
    ]
)
data class TaskForRoom(
    @PrimaryKey(autoGenerate = false)
    val id: String,
    val taskRoomId: String,
    val taskName: String,
    val context: String = "",
    val creatorId: String,
    val dueAt: Long? = null,
    val type: Int,
    val priority: Int,
    val hasDone: Boolean = false,
    val tags: String = "",
    val updatedAt: Long = 0L,
    val belongsToDate: Long = 0L,
    val expiryTime: Long? = null,
    val version: Long = 1L,
    val isDeleted: Boolean = false,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED,
    val hasRead: Boolean = false
)
