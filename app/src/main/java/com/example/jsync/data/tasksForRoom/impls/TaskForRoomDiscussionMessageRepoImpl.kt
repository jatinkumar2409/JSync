package com.example.jsync.data.tasksForRoom.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.ReportDiscussionMessageResponse
import com.example.jsync.data.models.StaleTaskDiscussionMessageError
import com.example.jsync.data.models.StaleTaskDiscussionMessageException
import com.example.jsync.data.models.TaskForRoomDiscussionMessageDTO
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomDiscussionMessageRepository
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.delete
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json

class TaskForRoomDiscussionMessageRepoImpl(
    private val manageToken: manageToken
) : TaskForRoomDiscussionMessageRepository {

    private val client = GetClient.getClient(
        connectionTimeout = 70_000L,
        requestTimeout = 70_000L,
        socketTimeout = 70_000L
    )

    private val json = Json { ignoreUnknownKeys = true }

    private fun parseConflictOrRaw(errorText: String): Exception {
        return try {
            val staleError = json.decodeFromString<StaleTaskDiscussionMessageError>(errorText)
            StaleTaskDiscussionMessageException(staleError)
        } catch (_: Exception) {
            Exception(errorText)
        }
    }

    private suspend fun mapException(e: Exception, fallbackMessage: String): Throwable {
        if (e is ResponseException && e.response.status == HttpStatusCode.Conflict) {
            val errorText = runCatching { e.response.bodyAsText() }.getOrDefault("")
            return parseConflictOrRaw(errorText)
        }
        return RetryRequest.toRepoException(e, fallbackMessage)
    }

    override suspend fun addTaskForRoomDiscussionMessage(dto: TaskForRoomDiscussionMessageDTO): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.post("/add_task_for_room_discussion_message") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(dto)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to add discussion message"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to add discussion message")
            Log.e("TaskDiscussionMsgRepo", "Error adding discussion message: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun updateTaskForRoomDiscussionMessage(dto: TaskForRoomDiscussionMessageDTO): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.put("/update_task_for_room_discussion_message") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(dto)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else if (response.status == HttpStatusCode.Conflict) {
                Result.failure(parseConflictOrRaw(response.bodyAsText()))
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to update discussion message"))
            }
        } catch (e: Exception) {
            val mapped = mapException(e, "Failed to update discussion message")
            Log.e("TaskDiscussionMsgRepo", "Error updating discussion message: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun deleteTaskForRoomDiscussionMessage(id: String, version: Long): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.delete("/delete_task_for_room_discussion_message?id=$id&version=$version") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else if (response.status == HttpStatusCode.Conflict) {
                Result.failure(parseConflictOrRaw(response.bodyAsText()))
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to delete discussion message"))
            }
        } catch (e: Exception) {
            val mapped = mapException(e, "Failed to delete discussion message")
            Log.e("TaskDiscussionMsgRepo", "Error deleting discussion message: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun reportDiscussionMessage(messageId: String): Result<ReportDiscussionMessageResponse> {
        val trimmedId = messageId.trim()
        if (trimmedId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message ID cannot be empty."))
        }
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.post("/report_discussion_message/${trimmedId.encodeURLPathPart()}") {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(response.body<ReportDiscussionMessageResponse>())
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to report discussion message"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to report discussion message")
            Log.e("TaskDiscussionMsgRepo", "Error reporting discussion message: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }
}
