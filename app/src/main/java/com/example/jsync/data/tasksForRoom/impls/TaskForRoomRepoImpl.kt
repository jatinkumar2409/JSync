package com.example.jsync.data.tasksForRoom.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.CreateTaskForRoomDTO
import com.example.jsync.data.models.TaskForRoomAssigneeDTO
import com.example.jsync.data.models.TaskForRoomDTO
import com.example.jsync.data.models.TaskRoomDTO
import com.example.jsync.data.models.TaskRoomMemberDTO
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository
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

class TaskForRoomRepoImpl(
    private val manageToken: manageToken
) : TaskForRoomRepository {

    private val client = GetClient.getClient(
        connectionTimeout = 30_000L,
        requestTimeout = 30_000L,
        socketTimeout = 30_000L
    )

    override suspend fun addTaskForRoom(createTaskForRoomDTO: CreateTaskForRoomDTO): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.post("/add_task_for_room") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(createTaskForRoomDTO)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to add task"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to add task")
            Log.e("TaskForRoomRepo", "Error adding task for room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun updateTaskForRoom(taskForRoomDTO: TaskForRoomDTO): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.put("/update_task_for_room") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(taskForRoomDTO)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to update task"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to update task")
            Log.e("TaskForRoomRepo", "Error updating task for room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun deleteTaskForRoom(roomId: String, taskForRoomId: String, version: Long): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.delete("/delete_task_for_room?room_id=$roomId&task_for_room_id=$taskForRoomId&version=$version") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to delete task"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to delete task")
            Log.e("TaskForRoomRepo", "Error deleting task for room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun getTasksForRoom(roomId: String): Result<List<TaskForRoomDTO>> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.get("/get_tasks_for_room?room_id=$roomId") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(response.body<List<TaskForRoomDTO>>())
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to fetch room tasks"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to fetch room tasks")
            Log.e("TaskForRoomRepo", "Error fetching tasks for room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun loadTasksForRoomByDate(
        roomId: String,
        startOfDay: Long,
        endOfDay: Long
    ): Result<List<TaskForRoomDTO>> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.get("/load_tasks_for_room_by_date?room_id=$roomId&start_of_day=$startOfDay&end_of_day=$endOfDay") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(response.body<List<TaskForRoomDTO>>())
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to load room tasks"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to load room tasks")
            Log.e("TaskForRoomRepo", "Error loading tasks for room by date: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun assignUserToTask(assignmentDTO: TaskForRoomAssigneeDTO): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.post("/assign_user_to_task") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(assignmentDTO)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to assign user"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to assign user")
            Log.e("TaskForRoomRepo", "Error assigning user to task: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun removeTaskAssignment(
        roomId: String,
        taskForRoomId: String,
        assigneeId: String
    ): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.delete("/remove_task_assignment?room_id=$roomId&task_for_room_id=$taskForRoomId&assignee_id=$assigneeId") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to remove assignment"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to remove assignment")
            Log.e("TaskForRoomRepo", "Error removing task assignment: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun updateTaskRoom(taskRoomDTO: TaskRoomDTO): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.put("/update_task_room") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(taskRoomDTO)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to update room"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to update room")
            Log.e("TaskForRoomRepo", "Error updating task room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun removeTaskRoom(taskRoomId: String, version: Long): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.delete("/remove_task_room?task_room_id=$taskRoomId&version=$version") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to remove room"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to remove room")
            Log.e("TaskForRoomRepo", "Error removing task room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun addTaskRoomMember(memberDTO: TaskRoomMemberDTO): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.post("/add_task_room_member") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(memberDTO)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to add member"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to add member")
            Log.e("TaskForRoomRepo", "Error adding task room member: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun removeTaskRoomMember(
        memberId: String,
        taskRoomId: String,
        version: Long
    ): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.delete("/remove_task_room_member?member_id=$memberId&task_room_id=$taskRoomId&version=$version") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to remove member"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to remove member")
            Log.e("TaskForRoomRepo", "Error removing task room member: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }
}
