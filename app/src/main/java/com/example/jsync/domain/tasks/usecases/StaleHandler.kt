package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.data.models.StaleTaskCompletionException
import com.example.jsync.data.models.StaleTaskException
import com.example.jsync.data.models.toTaskCompletion
import com.example.jsync.data.models.toTaskEntity
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.SYNC_STATE
import kotlinx.serialization.json.Json

object StaleHandler {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun handleStaleTaskError(
        rawJsonOrError: String,
        roomVersion: Long,
        taskDao: TaskDao
    ): Boolean {
        return try {
            val staleException = json.decodeFromString<StaleTaskException>(rawJsonOrError)
            val staleData = staleException.detail.data ?: return false
            val serverVersion = staleData.version

            taskDao.upsertTask(staleData.toTaskEntity(SYNC_STATE.SYNCED))
            Log.d("StaleHandler", "Handled stale task: updated Room DB with server task ${staleData.id} at version $serverVersion (room was $roomVersion)")

            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun handleStaleTaskCompletionError(
        rawJsonOrError: String,
        roomVersion: Long,
        taskCompletionDao: TaskCompletionDao
    ): Boolean {
        return try {
            val staleException = json.decodeFromString<StaleTaskCompletionException>(rawJsonOrError)
            val staleData = staleException.detail.data ?: return false
            val serverVersion = staleData.version

            taskCompletionDao.upsertTaskCompletion(staleData.toTaskCompletion(SYNC_STATE.SYNCED))
            Log.d("StaleHandler", "Handled stale task completion: updated Room DB with server completion ${staleData.id} at version $serverVersion (room was $roomVersion)")

            true
        } catch (_: Exception) {
            false
        }
    }
}
