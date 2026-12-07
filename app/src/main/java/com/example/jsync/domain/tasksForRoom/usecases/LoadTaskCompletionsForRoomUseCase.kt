package com.example.jsync.domain.tasksForRoom.usecases

import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import kotlinx.coroutines.flow.Flow

class LoadTaskCompletionsForRoomUseCase(
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao
) {
    fun executeOfDate(taskRoomId: String, date: Long): Flow<List<TaskCompletionForRoom>> {
        val startOfDay = timeHelper.getStartOfDay(date)
        val endOfDay = timeHelper.getEndOfDay(date)
        return taskCompletionForRoomDao.getTaskCompletionsForRoomByDate(taskRoomId, startOfDay, endOfDay)
    }

    fun executeAll(taskRoomId: String): Flow<List<TaskCompletionForRoom>> {
        return taskCompletionForRoomDao.getTaskCompletionsForRoom(taskRoomId)
    }
}
