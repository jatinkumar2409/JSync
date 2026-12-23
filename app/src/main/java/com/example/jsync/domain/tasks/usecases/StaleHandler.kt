package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.core.helpers.toTaskAssigneeForRoom
import com.example.jsync.core.helpers.toTaskCompletionForRoom
import com.example.jsync.core.helpers.toTaskForRoom
import com.example.jsync.core.helpers.toTaskForRoomDiscussionMessage
import com.example.jsync.core.helpers.toTaskRoomMember
import com.example.jsync.core.helpers.toTaskRoomSettings
import com.example.jsync.data.models.StaleTaskAssigneeForRoomError
import com.example.jsync.data.models.StaleTaskAssigneeForRoomException
import com.example.jsync.data.models.StaleTaskCompletionError
import com.example.jsync.data.models.StaleTaskCompletionException
import com.example.jsync.data.models.StaleTaskCompletionForRoomError
import com.example.jsync.data.models.StaleTaskCompletionForRoomException
import com.example.jsync.data.models.StaleTaskDiscussionMessageError
import com.example.jsync.data.models.StaleTaskDiscussionMessageException
import com.example.jsync.data.models.StaleTaskError
import com.example.jsync.data.models.StaleTaskException
import com.example.jsync.data.models.StaleTaskForRoomError
import com.example.jsync.data.models.StaleTaskForRoomException
import com.example.jsync.data.models.StaleTaskRoomMemberError
import com.example.jsync.data.models.StaleTaskRoomMemberException
import com.example.jsync.data.models.StaleTaskRoomSettingsError
import com.example.jsync.data.models.StaleTaskRoomSettingsException
import com.example.jsync.data.models.toTaskCompletion
import com.example.jsync.data.models.toTaskEntity
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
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
            val staleError = try {
                json.decodeFromString<StaleTaskException>(rawJsonOrError).detail
            } catch (_: Exception) {
                json.decodeFromString<StaleTaskError>(rawJsonOrError)
            }
            val staleData = staleError.data
            taskDao.upsertTask(staleData.toTaskEntity(SYNC_STATE.SYNCED))
            Log.d("StaleHandler", "Handled stale task: updated Room DB with server task ${staleData.id} at version ${staleData.version} (room version was $roomVersion)")
            true
        } catch (e: Exception) {
            Log.w("StaleHandler", "Failed to parse stale task error: ${e.message}")
            false
        }
    }

    suspend fun handleStaleTaskCompletionError(
        rawJsonOrError: String,
        roomVersion: Long,
        taskCompletionDao: TaskCompletionDao
    ): Boolean {
        return try {
            val staleError = try {
                json.decodeFromString<StaleTaskCompletionException>(rawJsonOrError).detail
            } catch (_: Exception) {
                json.decodeFromString<StaleTaskCompletionError>(rawJsonOrError)
            }
            val staleData = staleError.data
            taskCompletionDao.upsertTaskCompletion(staleData.toTaskCompletion(SYNC_STATE.SYNCED))
            Log.d("StaleHandler", "Handled stale task completion: updated Room DB with server completion ${staleData.taskId} at version ${staleData.version} (room version was $roomVersion)")
            true
        } catch (e: Exception) {
            Log.w("StaleHandler", "Failed to parse stale task completion error: ${e.message}")
            false
        }
    }

    suspend fun handleStaleTaskForRoomError(
        rawJsonOrError: String,
        roomVersion: Long,
        taskForRoomDao: TaskForRoomDao
    ): Boolean {
        return try {
            val staleError = try {
                json.decodeFromString<StaleTaskForRoomException>(rawJsonOrError).detail
            } catch (_: Exception) {
                json.decodeFromString<StaleTaskForRoomError>(rawJsonOrError)
            }
            val dto = staleError.data
            taskForRoomDao.upsertTaskForRoom(dto.toTaskForRoom(SYNC_STATE.SYNCED))
            Log.d("StaleHandler", "Handled stale room task: updated Room DB with server task ${dto.id} at version ${dto.version} (room version was $roomVersion)")
            true
        } catch (e: Exception) {
            Log.w("StaleHandler", "Failed to parse stale room task error: ${e.message}")
            false
        }
    }

    suspend fun handleStaleTaskCompletionForRoomError(
        rawJsonOrError: String,
        roomVersion: Long,
        taskCompletionForRoomDao: TaskCompletionForRoomDao
    ): Boolean {
        return try {
            val staleError = try {
                json.decodeFromString<StaleTaskCompletionForRoomException>(rawJsonOrError).detail
            } catch (_: Exception) {
                json.decodeFromString<StaleTaskCompletionForRoomError>(rawJsonOrError)
            }
            val dto = staleError.data
            taskCompletionForRoomDao.upsertTaskCompletionForRoom(dto.toTaskCompletionForRoom(SYNC_STATE.SYNCED))
            Log.d("StaleHandler", "Handled stale room task completion: updated Room DB with server completion ${dto.taskForRoomId} at version ${dto.version} (room version was $roomVersion)")
            true
        } catch (e: Exception) {
            Log.w("StaleHandler", "Failed to parse stale room task completion error: ${e.message}")
            false
        }
    }

    suspend fun handleStaleTaskAssigneeForRoomError(
        rawJsonOrError: String,
        roomVersion: Long,
        taskAssigneeForRoomDao: TaskAssigneeForRoomDao
    ): Boolean {
        return try {
            val staleError = try {
                json.decodeFromString<StaleTaskAssigneeForRoomException>(rawJsonOrError).detail
            } catch (_: Exception) {
                json.decodeFromString<StaleTaskAssigneeForRoomError>(rawJsonOrError)
            }
            val dto = staleError.data
            taskAssigneeForRoomDao.upsertAssignee(dto.toTaskAssigneeForRoom(SYNC_STATE.SYNCED))
            Log.d("StaleHandler", "Handled stale task assignee: updated Room DB with server assignee ${dto.assigneeId} at version ${dto.version} (room version was $roomVersion)")
            true
        } catch (e: Exception) {
            Log.w("StaleHandler", "Failed to parse stale task assignee error: ${e.message}")
            false
        }
    }

    suspend fun handleStaleTaskRoomMemberError(
        rawJsonOrError: String,
        roomVersion: Long,
        taskRoomMemberDao: TaskRoomMemberDao
    ): Boolean {
        return try {
            val staleError = try {
                json.decodeFromString<StaleTaskRoomMemberException>(rawJsonOrError).detail
            } catch (_: Exception) {
                json.decodeFromString<StaleTaskRoomMemberError>(rawJsonOrError)
            }
            val dto = staleError.data
            taskRoomMemberDao.upsertMember(dto.toTaskRoomMember(SYNC_STATE.SYNCED))
            Log.d("StaleHandler", "Handled stale room member: updated Room DB with server member ${dto.memberId} at version ${dto.version} (room version was $roomVersion)")
            true
        } catch (e: Exception) {
            Log.w("StaleHandler", "Failed to parse stale room member error: ${e.message}")
            false
        }
    }

    suspend fun handleStaleTaskRoomSettingsError(
        rawJsonOrError: String,
        roomVersion: Long,
        taskRoomSettingsDao: TaskRoomSettingsDao
    ): Boolean {
        return try {
            val staleError = try {
                json.decodeFromString<StaleTaskRoomSettingsException>(rawJsonOrError).detail
            } catch (_: Exception) {
                json.decodeFromString<StaleTaskRoomSettingsError>(rawJsonOrError)
            }
            val dto = staleError.data
            taskRoomSettingsDao.upsertSettings(dto.toTaskRoomSettings(taskRoomId = dto.allowMembersToCreateTasks.toString(), syncState = SYNC_STATE.SYNCED))
            Log.d("StaleHandler", "Handled stale room settings: updated Room DB with server settings at version ${dto.version} (room version was $roomVersion)")
            true
        } catch (e: Exception) {
            Log.w("StaleHandler", "Failed to parse stale room settings error: ${e.message}")
            false
        }
    }

    suspend fun handleStaleTaskDiscussionMessageError(
        rawJsonOrError: String,
        roomVersion: Long,
        taskForRoomDiscussionMessageDao: TaskForRoomDiscussionMessageDao
    ): Boolean {
        return try {
            val staleError = try {
                json.decodeFromString<StaleTaskDiscussionMessageException>(rawJsonOrError).detail
            } catch (_: Exception) {
                json.decodeFromString<StaleTaskDiscussionMessageError>(rawJsonOrError)
            }
            val dto = staleError.data
            taskForRoomDiscussionMessageDao.upsertMessage(dto.toTaskForRoomDiscussionMessage(SYNC_STATE.SYNCED))
            Log.d("StaleHandler", "Handled stale discussion message: updated Room DB with server message ${dto.id} at version ${dto.version} (room version was $roomVersion)")
            true
        } catch (e: Exception) {
            Log.w("StaleHandler", "Failed to parse stale discussion message error: ${e.message}")
            false
        }
    }
}
