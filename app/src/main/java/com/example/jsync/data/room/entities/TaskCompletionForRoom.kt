package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "taskCompletionForRooms",
    primaryKeys = ["taskForRoomId"],
    foreignKeys = [
        ForeignKey(
            entity = TaskForRoom::class,
            parentColumns = ["id"],
            childColumns = ["taskForRoomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["taskForRoomId"], unique = true)]
)
data class TaskCompletionForRoom(
    val taskForRoomId: String,
    val completedBy: String = "",
    val completionDate: Long = 0L,
    val version: Long = 1L,
    val isDeleted: Boolean = false,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
)
