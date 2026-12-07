package com.example.jsync.domain.tasksForRoom.usecases

import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.entities.TaskForRoom
import kotlinx.coroutines.flow.Flow

class LoadTasksForRoomByDateUseCase(
    private val taskForRoomDao: TaskForRoomDao
) {
    fun execute(taskRoomId: String, belongsToDate: Long): Flow<List<TaskForRoom>> {
        val startOfDay = timeHelper.getStartOfDay(belongsToDate)
        val endOfDay = timeHelper.getEndOfDay(belongsToDate)
        return taskForRoomDao.getTasksForRoomByDate(taskRoomId, startOfDay, endOfDay)
    }
}
