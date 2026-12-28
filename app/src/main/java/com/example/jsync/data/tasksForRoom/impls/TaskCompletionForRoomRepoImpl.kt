package com.example.jsync.data.tasksForRoom.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.TaskCompletionForRoomDTO
import com.example.jsync.domain.tasksForRoom.repos.TaskCompletionForRoomRepository
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess

class TaskCompletionForRoomRepoImpl(
    private val manageToken: manageToken
) : TaskCompletionForRoomRepository {

    private val client = GetClient.getClient(
        connectionTimeout = 30_000L,
        requestTimeout = 30_000L,
        socketTimeout = 30_000L
    )

    override suspend fun addTaskCompletionForRoom(
        taskCompletionForRoomDTO: TaskCompletionForRoomDTO
    ): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.post("/add_task_completion_for_room") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(taskCompletionForRoomDTO)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to add task completion"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to add task completion")
            Log.e("TaskCompForRoomRepo", "Error adding task completion for room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun deleteTaskCompletionForRoom(
        taskForRoomId: String,
        version: Long
    ): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.delete("/delete_task_completion_for_room?task_for_room_id=$taskForRoomId&version=$version") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to delete task completion"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to delete task completion")
            Log.e("TaskCompForRoomRepo", "Error deleting task completion for room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun loadTaskCompletionsForRoom(
        roomId: String,
        startOfDay: Long,
        endOfDay: Long
    ): Result<List<TaskCompletionForRoomDTO>> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.get("/load_task_completions_for_room?room_id=$roomId&start_of_day=$startOfDay&end_of_day=$endOfDay") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(response.body<List<TaskCompletionForRoomDTO>>())
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to load task completions"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to load task completions")
            Log.e("TaskCompForRoomRepo", "Error loading task completions for room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }
}
