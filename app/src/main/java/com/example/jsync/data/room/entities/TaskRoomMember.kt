package com.example.jsync.data.room.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "taskRoomMembers",
    primaryKeys = ["memberId", "taskRoomId"],
    foreignKeys = [
        ForeignKey(
            entity = TaskRoom::class,
            parentColumns = ["id"],
            childColumns = ["taskRoomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["memberId", "taskRoomId"], unique = true),
        Index(value = ["taskRoomId"])
    ]
)
data class TaskRoomMember(
    val memberId: String,
    val taskRoomId: String,
    val isAdmin: Boolean = false,
    val version: Long = 1L,
    val removedOn: Long? = null,
    val joinedAt: Long,
    val syncState: SYNC_STATE = SYNC_STATE.UNSYNCED
)
