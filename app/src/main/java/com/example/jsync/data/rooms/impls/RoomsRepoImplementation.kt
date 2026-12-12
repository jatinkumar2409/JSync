package com.example.jsync.data.rooms.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.AddTaskRoomDTO
import com.example.jsync.data.models.ErrorResponse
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
                val token = manageToken.getAccessToken() ?: ""
                val response = client.get("/get_joined_rooms") {
                    header("Authorization", "Bearer $token")
                }
                if (response.status.isSuccess()) {
                    response.body<List<TaskRoomDTO>>()
                } else {
                    val errorBody = response.body<ErrorResponse>()
                    throw Exception(errorBody.detail)
                }
            }
            Result.success(rooms)
        } catch (e: Exception) {
            Log.e("RoomsRepoImpl", "Failed to fetch joined rooms: ${e.message}", e)
            Result.failure(e)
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
                val errorBody = response.body<ErrorResponse>()
                Result.failure(Exception(errorBody.detail))
            }
        } catch (e: Exception) {
            Log.e("RoomsRepoImpl", "Error creating room: ${e.message}", e)
            Result.failure(e)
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
                val errorBody = response.body<ErrorResponse>()
                Result.failure(Exception(errorBody.detail))
            }
        } catch (e: Exception) {
            Log.e("RoomsRepoImpl", "Error joining room: ${e.message}", e)
            Result.failure(e)
        }
    }
}
