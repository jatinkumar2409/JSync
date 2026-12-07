package com.example.jsync.domain.tasks.usecases

import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.TaskEntity
import kotlinx.coroutines.flow.Flow

class GetTasksOfDateUseCase(
    private val taskDao: TaskDao
) {
    fun execute(belongsToDate: Long, userId: String): Flow<List<TaskEntity>> {
        return taskDao.getTasksByDate(
            userId = userId,
            startOfDay = timeHelper.getStartOfDay(belongsToDate),
            endOfDay = timeHelper.getEndOfDay(belongsToDate)
        )
    }
}
