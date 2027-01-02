package com.example.jsync.data.tasks.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.TaskDTO
import com.example.jsync.domain.tasks.repos.TaskRepository
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess

class TaskRepoImplementation(private val manageToken: manageToken) : TaskRepository {
    private val client = GetClient.getClient(connectionTimeout = 70_000L, requestTimeout = 70_000L, socketTimeout = 100_000L)

    override suspend fun addTask(taskDTO: TaskDTO): Result<Boolean> {
        val token = manageToken.getAccessToken() ?: ""
        if (token.trim().isEmpty()) return Result.failure(Exception("User Id is empty"))
        return try {
            val response = client.post("/add_task") {
                header("Authorization", "Bearer $token")
                setBody(taskDTO)
                contentType(ContentType.Application.Json)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to add task"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to add task")
            Log.d("tag", "error ${mapped.message}")
            Result.failure(mapped)
        }
    }

    override suspend fun getTasks(): Result<List<TaskDTO>> {
        val token = manageToken.getAccessToken() ?: ""
        if (token.trim().isEmpty()) return Result.failure(Exception("Token is empty"))
        return try {
            Log.d("tag", "Access token is $token")
            val response = client.get("/get_tasks") {
                header("Authorization", "Bearer $token")
            }
            Log.d("tag1", "Status is success")
            Result.success(response.body())
        } catch (e: Exception) {
            throw RetryRequest.toRepoException(e, "Failed to fetch tasks")
        }
    }

    override suspend fun updateTask(task: TaskDTO): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.put("/update_task") {
                header("Authorization", "Bearer $token")
                setBody(task)
                contentType(ContentType.Application.Json)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to update task"))
            }
        } catch (e: Exception) {
            Result.failure(RetryRequest.toRepoException(e, "Failed to update task"))
        }
    }

    override suspend fun deleteTask(taskId: String): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.delete("/delete_task?task_id=$taskId") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to delete task"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to delete task")
            Log.d("worker", mapped.message.toString())
            Result.failure(mapped)
        }
    }
}
