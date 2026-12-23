package com.example.jsync.data.models

import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.data.room.entities.TaskRoom

data class RoomUnreadCount(
    val taskRoomId: String,
    val unreadCount: Int
)

data class TaskUnreadCount(
    val taskForRoomId: String,
    val unreadCount: Int
)

data class RoomWithUnreadTasks(
    val room: TaskRoom,
    val unreadTasksCount: Int = 0
)

data class TaskForRoomWithUnreadMessages(
    val task: TaskForRoom,
    val unreadMessagesCount: Int = 0
)
