package com.example.jsync.core.helpers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.domain.tasksForRoom.usecases.RetryTaskAssigneeForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RetryTaskCompletionForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RetryTaskDiscussionMessageForRoomUseCase
import com.example.jsync.domain.tasksForRoom.usecases.RetryTaskForRoomUseCase

class SyncWorkerForRoomTasks(
    context: Context,
    params: WorkerParameters,
    private val taskForRoomDao: TaskForRoomDao,
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val taskForRoomDiscussionMessageDao: TaskForRoomDiscussionMessageDao,
    private val retryTaskForRoomUseCase: RetryTaskForRoomUseCase,
    private val retryTaskCompletionForRoomUseCase: RetryTaskCompletionForRoomUseCase,
    private val retryTaskAssigneeForRoomUseCase: RetryTaskAssigneeForRoomUseCase,
    private val retryTaskDiscussionMessageForRoomUseCase: RetryTaskDiscussionMessageForRoomUseCase
) : CoroutineWorker(appContext = context, params = params) {

    override suspend fun doWork(): Result {
        Log.d("ROOM_WORKER", "---- SyncWorkerForRoomTasks START ----")

        return try {
            val pendingTasks = taskForRoomDao.getPendingTasksForRoom()
            val pendingCompletions = taskCompletionForRoomDao.getPendingTaskCompletionsForRoom()
            val pendingAssignees = taskAssigneeForRoomDao.getPendingAssigneesForRoom()
            val pendingMessages = taskForRoomDiscussionMessageDao.getPendingMessages()

            Log.d("ROOM_WORKER", "Pending room tasks: ${pendingTasks.size}, completions: ${pendingCompletions.size}, assignees: ${pendingAssignees.size}, messages: ${pendingMessages.size}")

            var shouldRetry = false

            for (task in pendingTasks) {
                try {
                    retryTaskForRoomUseCase.execute(task)
                } catch (e: Exception) {
                    if (RetryRequest.isRetriableError(e)) {
                        Log.w("ROOM_WORKER", "Retriable error for room task ${task.id}: ${e.message}")
                        shouldRetry = true
                    } else {
                        Log.e("ROOM_WORKER", "Non-retriable error for room task ${task.id}: ${e.message}. Skipping WorkManager retry.")
                    }
                }
            }

            for (completion in pendingCompletions) {
                try {
                    retryTaskCompletionForRoomUseCase.execute(completion)
                } catch (e: Exception) {
                    if (RetryRequest.isRetriableError(e)) {
                        Log.w("ROOM_WORKER", "Retriable error for room completion ${completion.taskForRoomId}: ${e.message}")
                        shouldRetry = true
                    } else {
                        Log.e("ROOM_WORKER", "Non-retriable error for room completion ${completion.taskForRoomId}: ${e.message}. Skipping WorkManager retry.")
                    }
                }
            }

            for (assignee in pendingAssignees) {
                try {
                    retryTaskAssigneeForRoomUseCase.execute(assignee)
                } catch (e: Exception) {
                    if (RetryRequest.isRetriableError(e)) {
                        Log.w("ROOM_WORKER", "Retriable error for room assignee ${assignee.assigneeId}: ${e.message}")
                        shouldRetry = true
                    } else {
                        Log.e("ROOM_WORKER", "Non-retriable error for room assignee ${assignee.assigneeId}: ${e.message}. Skipping WorkManager retry.")
                    }
                }
            }

            for (message in pendingMessages) {
                try {
                    retryTaskDiscussionMessageForRoomUseCase.execute(message)
                } catch (e: Exception) {
                    if (RetryRequest.isRetriableError(e)) {
                        Log.w("ROOM_WORKER", "Retriable error for room discussion message ${message.id}: ${e.message}")
                        shouldRetry = true
                    } else {
                        Log.e("ROOM_WORKER", "Non-retriable error for room discussion message ${message.id}: ${e.message}. Skipping WorkManager retry.")
                    }
                }
            }

            val finalResult = if (shouldRetry) Result.retry() else Result.success()
            Log.d("ROOM_WORKER", "---- SyncWorkerForRoomTasks END (${finalResult::class.simpleName}) ----")
            finalResult
        } catch (e: Exception) {
            Log.e("ROOM_WORKER", "Global SyncWorkerForRoomTasks Exception: ${e.message}", e)
            if (RetryRequest.isRetriableError(e)) Result.retry() else Result.failure()
        }
    }
}
