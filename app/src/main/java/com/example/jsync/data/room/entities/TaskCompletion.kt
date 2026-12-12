package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "taskCompletions",
    primaryKeys = ["taskId"],
    indices = [Index(value = ["taskId"], unique = true)]
)
data class TaskCompletion(
    val taskId: String,
    val completionDate: Long,
    val version: Long = 1L,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
)
