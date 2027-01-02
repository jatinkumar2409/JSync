package com.example.jsync.data.sync.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.PersonalSyncDataDTO
import com.example.jsync.data.models.RoomSyncDataDTO
import com.example.jsync.data.models.UnifiedSyncDataDTO
import com.example.jsync.domain.sync.repos.SyncRepository
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.isSuccess

class SyncRepoImpl(
    private val manageToken: manageToken
) : SyncRepository {

    private val client = GetClient.getClient(
        connectionTimeout = 70_000L,
        requestTimeout = 70_000L,
        socketTimeout = 100_000L
    )

    override suspend fun syncData(sinceSeq: Long): Result<UnifiedSyncDataDTO> {
        if (!manageToken.hasActiveSession()) {
            Log.d("SyncRepoImpl", "Skipping unified sync: No active session")
            return Result.failure(Exception("No active session tokens"))
        }
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val url = if (sinceSeq > 0L) "/sync_data?since_seq=$sinceSeq" else "/sync_data"
            val response = client.get(url) {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(response.body<UnifiedSyncDataDTO>())
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to sync data"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to sync data")
            Log.e("SyncRepoImpl", "Error syncing unified data: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun syncPersonalTask(sinceSeq: Long): Result<PersonalSyncDataDTO> {
        if (!manageToken.hasActiveSession()) {
            Log.d("SyncRepoImpl", "Skipping personal sync: No active session")
            return Result.failure(Exception("No active session tokens"))
        }
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val url = if (sinceSeq > 0L) "/sync_personal_data?since_seq=$sinceSeq" else "/sync_personal_data"
            val response = client.get(url) {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(response.body<PersonalSyncDataDTO>())
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to sync personal tasks"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to sync personal tasks")
            Log.e("SyncRepoImpl", "Error syncing personal task data: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun syncRooms(sinceSeq: Long): Result<RoomSyncDataDTO> {
        if (!manageToken.hasActiveSession()) {
            Log.d("SyncRepoImpl", "Skipping room sync: No active session")
            return Result.failure(Exception("No active session tokens"))
        }
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val url = if (sinceSeq > 0L) "/sync_room_data?since_seq=$sinceSeq" else "/sync_room_data"
            val response = client.get(url) {
                header("Authorization", "Bearer $token")
            }
            if (response.status.isSuccess()) {
                Result.success(response.body<RoomSyncDataDTO>())
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to sync rooms"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to sync rooms")
            Log.e("SyncRepoImpl", "Error syncing room data: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }
}
