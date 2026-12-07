package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "taskForRoomAssignees",
    foreignKeys = [
        ForeignKey(
            entity = TaskForRoom::class,
            parentColumns = ["id"],
            childColumns = ["taskForRoomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["taskForRoomId"]),
        Index(value = ["taskRoomId"]),
        Index(value = ["assigneeId"])
    ]
)
data class TaskAssigneeForRoom(
    @PrimaryKey(autoGenerate = false)
    val id: String,
    val taskRoomId: String,
    val taskForRoomId: String,
    val assigneeId: String,
    val assignedBy: String = "",
    val createdAt: Long = 0L,
    val version: Long = 1L,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
)
