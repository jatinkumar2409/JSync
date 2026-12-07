package com.example.jsync.domain.tasks.usecases

import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.entities.TaskCompletion
import kotlinx.coroutines.flow.Flow

class LoadTaskCompletionsUseCase(
    private val taskCompletionDao: TaskCompletionDao
) {
    fun executeOfDate(date: Long, userId: String): Flow<List<TaskCompletion>> {
        val startOfDay = timeHelper.getStartOfDay(date)
        val endOfDay = timeHelper.getEndOfDay(date)
        return taskCompletionDao.getTaskCompletionOfDate(
            startDate = startOfDay,
            endDate = endOfDay,
            userId = userId
        )
    }

    fun executeAll(): Flow<List<TaskCompletion>> {
        return taskCompletionDao.getAllTaskCompletions()
    }
}
