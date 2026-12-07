package com.example.jsync.domain.tasks.usecases

import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.TaskEntity
import kotlinx.coroutines.flow.Flow

class LoadAllTasksUseCase(
    private val taskDao: TaskDao
) {
    fun execute(): Flow<List<TaskEntity>> {
        return taskDao.getAllTasks()
    }

    fun executeDisplayable(userId: String): Flow<List<TaskEntity>> {
        return taskDao.getDisplayableTasks(userId)
    }
}
