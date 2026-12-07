package com.example.jsync.domain.tasks.usecases

import com.example.jsync.data.models.TaskCompletionDTO
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo

class LoadTaskCompletionsServerUseCase(
    private val taskCompletionRepo: TaskCompletionRepo
) {
    suspend fun executeOfDate(date: Long, toBeDeleted: Set<String>, onError: (String) -> Unit) {
        taskCompletionRepo.loadTaskCompletionOfDateFromServer(toBeDeleted, date, onError)
    }

    suspend fun executeAll(): Result<List<TaskCompletionDTO>> {
        return taskCompletionRepo.loadTasksCompletion()
    }
}
