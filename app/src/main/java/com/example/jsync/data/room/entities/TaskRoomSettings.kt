package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "taskRoomSettings",
    foreignKeys = [
        ForeignKey(
            entity = TaskRoom::class,
            parentColumns = ["id"],
            childColumns = ["taskRoomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["taskRoomId"], unique = true)]
)
data class TaskRoomSettings(
    @PrimaryKey(autoGenerate = false)
    val taskRoomId: String,
    val allowMembersToCreateTasks: Boolean = false,
    val allowMembersToAssignTasks: Boolean = false,
    val version: Long = 1L,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
)
