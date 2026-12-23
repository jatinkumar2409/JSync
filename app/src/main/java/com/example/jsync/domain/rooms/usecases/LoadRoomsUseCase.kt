package com.example.jsync.domain.rooms.usecases

import com.example.jsync.data.models.RoomWithUnreadTasks
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class LoadRoomsUseCase(
    private val taskRoomDao: TaskRoomDao,
    private val taskForRoomDao: TaskForRoomDao
) {
    fun execute(): Flow<List<RoomWithUnreadTasks>> {
        return combine(
            taskRoomDao.getAllJoinedRooms(),
            taskForRoomDao.getUnreadTaskCountsByRoom()
        ) { rooms, unreadCounts ->
            val unreadMap = unreadCounts.associate { it.taskRoomId to it.unreadCount }
            rooms.map { room ->
                RoomWithUnreadTasks(
                    room = room,
                    unreadTasksCount = unreadMap[room.id] ?: 0
                )
            }
        }
    }
}
