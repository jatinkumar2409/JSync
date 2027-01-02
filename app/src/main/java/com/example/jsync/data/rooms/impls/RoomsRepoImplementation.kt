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
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class RoomsRepoImplementation(
    private val manageToken: manageToken,
    private val tokenAuthenticator: TokenAuthenticator
) : RoomsRepository {

    private val client = GetClient.getClient(
        connectionTimeout = 70_000L,
        requestTimeout = 70_000L,
        socketTimeout = 70_000L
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

    override suspend fun changeRoomPassword(
        roomId: String,
        oldPassword: String,
        newPassword: String
    ): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.post("/change_room_password") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(
                    ChangeRoomPasswordRequest(
                        roomId = roomId,
                        oldPassword = oldPassword,
                        newPassword = newPassword
                    )
                )
            }
            if (response.status.isSuccess()) {
                val body = response.body<RoomPasswordSuccessResponse>()
                Result.success(body.success)
            } else {
                val error = RetryRequest.fromErrorResponse(response, "Failed to change room password")
                Log.e("RoomsRepoImpl", "Failed to change room password: ${error.message}")
                Result.failure(error)
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to change room password")
            Log.e("RoomsRepoImpl", "Error changing room password: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun verifyAndResetRoomPassword(
        roomId: String,
        token: String,
        password: String
    ): Result<Boolean> {
        return try {
            val accessToken = manageToken.getAccessToken() ?: ""
            val response = client.post("/verify_and_reset_room_password") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(
                    VerifyAndResetRoomPasswordRequest(
                        roomId = roomId,
                        token = token,
                        password = password
                    )
                )
            }
            if (response.status.isSuccess()) {
                val body = response.body<RoomPasswordSuccessResponse>()
                Result.success(body.success)
            } else {
                val error = RetryRequest.fromErrorResponse(response, "Failed to reset room password")
                Log.e("RoomsRepoImpl", "Failed to reset room password: ${error.message}")
                Result.failure(error)
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to reset room password")
            Log.e("RoomsRepoImpl", "Error resetting room password: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun saveRoomSettings(
        roomId: String,
        allowMembersToCreateTasks: Boolean,
        allowMembersToAssignTasks: Boolean
    ): Result<Boolean> = executeRoomAction("Failed to save room settings") { token ->
        client.post("/save_room_settings") {
            header("Authorization", "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(
                SaveRoomSettingsRequest(
                    roomId = roomId,
                    allowMembersToCreateTasks = allowMembersToCreateTasks,
                    allowMembersToAssignTasks = allowMembersToAssignTasks
                )
            )
        }
    }

    override suspend fun createGroupAdmin(roomId: String, memberId: String): Result<Boolean> =
        executeRoomAction("Failed to promote member to admin") { token ->
            client.post("/create_group_admin") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(RoomMemberActionRequest(roomId = roomId, memberId = memberId))
            }
        }

    override suspend fun leaveGroup(roomId: String): Result<Boolean> =
        executeRoomAction("Failed to leave group") { token ->
            client.post("/leave_group") {
                header("Authorization", "Bearer $token")
                parameter("room_id", roomId)
            }
        }

    override suspend fun deleteGroup(roomId: String): Result<Boolean> =
        executeRoomAction("Failed to delete group") { token ->
            client.delete("/delete_group") {
                header("Authorization", "Bearer $token")
                parameter("room_id", roomId)
            }
        }

    override suspend fun removeMemberFromRoom(roomId: String, memberId: String): Result<Boolean> =
        executeRoomAction("Failed to remove member from room") { token ->
            client.post("/remove_member_from_room") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(RoomMemberActionRequest(roomId = roomId, memberId = memberId))
            }
        }

    override suspend fun removeMemberAndBlockFromRoom(roomId: String, memberId: String): Result<Boolean> =
        executeRoomAction("Failed to remove and block member from room") { token ->
            client.post("/remove_member_and_block_from_room") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(RoomMemberActionRequest(roomId = roomId, memberId = memberId))
            }
        }

    override suspend fun removeAsAdmin(roomId: String, memberId: String): Result<Boolean> =
        executeRoomAction("Failed to remove admin privileges") { token ->
            client.post("/remove_as_admin") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(RoomMemberActionRequest(roomId = roomId, memberId = memberId))
            }
        }

    private suspend inline fun executeRoomAction(
        fallbackError: String,
        crossinline request: suspend (String) -> HttpResponse
    ): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = request(token)
            if (response.status.isSuccess()) {
                val body = response.body<RoomPasswordSuccessResponse>()
                Result.success(body.success)
            } else {
                val error = RetryRequest.fromErrorResponse(response, fallbackError)
                Log.e("RoomsRepoImpl", "$fallbackError: ${error.message}")
                Result.failure(error)
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, fallbackError)
            Log.e("RoomsRepoImpl", "$fallbackError: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }
}

@Serializable
private data class ChangeRoomPasswordRequest(
    val roomId: String,
    val oldPassword: String,
    val newPassword: String
)

@Serializable
private data class VerifyAndResetRoomPasswordRequest(
    val roomId: String,
    val token: String,
    val password: String
)

@Serializable
private data class SaveRoomSettingsRequest(
    val roomId: String,
    @SerialName("allow_members_to_create_tasks")
    val allowMembersToCreateTasks: Boolean,
    @SerialName("allow_members_to_assign_tasks")
    val allowMembersToAssignTasks: Boolean
)

@Serializable
private data class RoomMemberActionRequest(
    val roomId: String,
    val memberId: String
)

@Serializable
private data class RoomPasswordSuccessResponse(
    val success: Boolean
)
