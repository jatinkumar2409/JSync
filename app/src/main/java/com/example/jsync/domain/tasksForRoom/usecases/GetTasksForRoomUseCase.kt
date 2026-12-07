package com.example.jsync.domain.tasksForRoom.usecases

import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.TaskForRoom
import kotlinx.coroutines.flow.Flow

class GetTasksForRoomUseCase(
    private val taskForRoomDao: TaskForRoomDao
) {
    fun execute(taskRoomId: String): Flow<List<TaskForRoom>> {
        return taskForRoomDao.getTasksForRoom(taskRoomId)
    }
}
