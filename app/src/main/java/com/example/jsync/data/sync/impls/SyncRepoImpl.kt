package com.example.jsync.data.sync.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.ErrorResponse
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
        connectionTimeout = 30_000L,
        requestTimeout = 30_000L,
        socketTimeout = 60_000L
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
                val errorBody = response.body<ErrorResponse>()
                Result.failure(Exception(errorBody.detail))
            }
        } catch (e: Exception) {
            Log.e("SyncRepoImpl", "Error syncing unified data: ${e.message}", e)
            Result.failure(e)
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
                val errorBody = response.body<ErrorResponse>()
                Result.failure(Exception(errorBody.detail))
            }
        } catch (e: Exception) {
            Log.e("SyncRepoImpl", "Error syncing personal task data: ${e.message}", e)
            Result.failure(e)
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
                val errorBody = response.body<ErrorResponse>()
                Result.failure(Exception(errorBody.detail))
            }
        } catch (e: Exception) {
            Log.e("SyncRepoImpl", "Error syncing room data: ${e.message}", e)
            Result.failure(e)
        }
    }
}
