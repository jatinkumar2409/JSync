package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "taskCompletionForRooms",
    foreignKeys = [
        ForeignKey(
            entity = TaskRoom::class,
            parentColumns = ["id"],
            childColumns = ["taskRoomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["taskRoomId"]), Index(value = ["taskForRoomId"])]
)
data class TaskCompletionForRoom(
    @PrimaryKey(autoGenerate = false)
    val id: String,
    val taskRoomId: String,
    val taskForRoomId: String,
    val completedBy: String = "",
    val completionDate: Long = 0L,
    val version: Long = 1L,
    val isDeleted: Boolean = false,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
)
