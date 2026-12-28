package com.example.jsync.data.rooms.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.AddTaskRoomDTO
import com.example.jsync.data.models.JoinRoomsResponseDTO
import com.example.jsync.data.models.JoinTaskRoomDTO
import com.example.jsync.data.models.TaskRoomDTO
import com.example.jsync.domain.rooms.repos.RoomsRepository
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess

class RoomsRepoImplementation(
    private val manageToken: manageToken,
    private val tokenAuthenticator: TokenAuthenticator
) : RoomsRepository {

    private val client = GetClient.getClient(
        connectionTimeout = 30_000L,
        requestTimeout = 30_000L,
        socketTimeout = 30_000L
    )

    override suspend fun getJoinedRooms(): Result<List<TaskRoomDTO>> {
        return try {
            val rooms = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                try {
                    val token = manageToken.getAccessToken() ?: ""
                    val response = client.get("/get_joined_rooms") {
                        header("Authorization", "Bearer $token")
                    }
                    if (response.status.isSuccess()) {
                        response.body<List<TaskRoomDTO>>()
                    } else {
                        throw RetryRequest.fromErrorResponse(response, "Failed to fetch joined rooms")
                    }
                } catch (e: Exception) {
                    throw RetryRequest.toRepoException(e, "Failed to fetch joined rooms")
                }
            }
            Result.success(rooms)
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to fetch joined rooms")
            Log.e("RoomsRepoImpl", "Failed to fetch joined rooms: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun createRoom(addTaskRoomDTO: AddTaskRoomDTO): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            if (token.trim().isEmpty()) return Result.failure(Exception("Token is empty"))
            val response = client.post("/add_task_room") {
                header("Authorization", "Bearer $token")
                setBody(addTaskRoomDTO)
                contentType(ContentType.Application.Json)
            }
            if (response.status.isSuccess()) {
                Result.success(true)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to create room"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to create room")
            Log.e("RoomsRepoImpl", "Error creating room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun joinRoom(joinTaskRoomDTO: JoinTaskRoomDTO): Result<JoinRoomsResponseDTO> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            if (token.trim().isEmpty()) return Result.failure(Exception("Token is empty"))
            val response = client.post("/join_task_room") {
                header("Authorization", "Bearer $token")
                setBody(joinTaskRoomDTO)
                contentType(ContentType.Application.Json)
            }
            if (response.status.isSuccess()) {
                Result.success(response.body<JoinRoomsResponseDTO>())
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to join room"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to join room")
            Log.e("RoomsRepoImpl", "Error joining room: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }
}
