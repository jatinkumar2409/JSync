package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "taskForRoomAssignees",
    primaryKeys = ["taskRoomId", "taskForRoomId", "assigneeId"],
    foreignKeys = [
        ForeignKey(
            entity = TaskForRoom::class,
            parentColumns = ["id"],
            childColumns = ["taskForRoomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["taskRoomId", "taskForRoomId", "assigneeId"], unique = true),
        Index(value = ["taskForRoomId"]),
        Index(value = ["assigneeId"])
    ]
)
data class TaskAssigneeForRoom(
    val taskRoomId: String,
    val taskForRoomId: String,
    val assigneeId: String,
    val assignedBy: String = "",
    val createdAt: Long = 0L,
    val version: Long = 1L,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
)
