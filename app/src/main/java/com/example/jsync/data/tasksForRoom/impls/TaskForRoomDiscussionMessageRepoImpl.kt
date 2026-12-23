package com.example.jsync.data.tasksForRoom.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.StaleTaskDiscussionMessageError
import com.example.jsync.data.models.StaleTaskDiscussionMessageException
import com.example.jsync.data.models.TaskForRoomDiscussionMessageDTO
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomDiscussionMessageRepository
import io.ktor.client.request.delete
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json

class TaskForRoomDiscussionMessageRepoImpl(
    private val manageToken: manageToken
) : TaskForRoomDiscussionMessageRepository {

    private val client = GetClient.getClient(
        connectionTimeout = 30_000L,
        requestTimeout = 30_000L,
        socketTimeout = 30_000L
    )

    private val json = Json { ignoreUnknownKeys = true }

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
                val errorText = response.bodyAsText()
                Result.failure(Exception(errorText))
            }
        } catch (e: Exception) {
            Log.e("TaskDiscussionMsgRepo", "Error adding discussion message: ${e.message}", e)
            Result.failure(e)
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
                val errorText = response.bodyAsText()
                try {
                    val staleError = json.decodeFromString<StaleTaskDiscussionMessageError>(errorText)
                    Result.failure(StaleTaskDiscussionMessageException(staleError))
                } catch (pe: Exception) {
                    Result.failure(Exception(errorText))
                }
            } else {
                val errorText = response.bodyAsText()
                Result.failure(Exception(errorText))
            }
        } catch (e: Exception) {
            Log.e("TaskDiscussionMsgRepo", "Error updating discussion message: ${e.message}", e)
            Result.failure(e)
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
                val errorText = response.bodyAsText()
                try {
                    val staleError = json.decodeFromString<StaleTaskDiscussionMessageError>(errorText)
                    Result.failure(StaleTaskDiscussionMessageException(staleError))
                } catch (pe: Exception) {
                    Result.failure(Exception(errorText))
                }
            } else {
                val errorText = response.bodyAsText()
                Result.failure(Exception(errorText))
            }
        } catch (e: Exception) {
            Log.e("TaskDiscussionMsgRepo", "Error deleting discussion message: ${e.message}", e)
            Result.failure(e)
        }
    }
}
