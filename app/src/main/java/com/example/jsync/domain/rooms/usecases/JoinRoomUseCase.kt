package com.example.jsync.domain.rooms.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.toRoomUser
import com.example.jsync.core.helpers.toTaskAssigneeForRoom
import com.example.jsync.core.helpers.toTaskCompletionForRoom
import com.example.jsync.core.helpers.toTaskForRoom
import com.example.jsync.core.helpers.toTaskRoom
import com.example.jsync.core.helpers.toTaskRoomMember
import com.example.jsync.core.helpers.toTaskRoomSettings
import com.example.jsync.data.models.JoinTaskRoomDTO
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.domain.rooms.repos.RoomsRepository

class JoinRoomUseCase(
    private val roomsRepository: RoomsRepository,
    private val taskRoomDao: TaskRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val roomUserDao: RoomUserDao,
    private val taskForRoomDao: TaskForRoomDao,
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val taskRoomSettingsDao: TaskRoomSettingsDao,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(
        joinTaskRoomDTO: JoinTaskRoomDTO
    ): Result<TaskRoom?> {
        return try {
            Log.d("JoinRoomUseCase", "Attempting to join room ${joinTaskRoomDTO.roomId} on backend with exponential backoff...")
            val response = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                roomsRepository.joinRoom(joinTaskRoomDTO)
            }

            if (response.isSuccess) {
                val joinData = response.getOrNull() ?: return Result.failure(Exception("Empty join room response from backend"))
                val roomId = joinData.roomInfo.id
                Log.d("JoinRoomUseCase", "Backend successfully joined room $roomId with ${joinData.members.size} members and ${joinData.tasks.size} tasks")

                // 1. Save Room Info & Settings (keep the entered password instead of the server hash)
                val roomToSave = joinData.roomInfo.toTaskRoom(syncState = SYNC_STATE.SYNCED)
                    .copy(password = joinTaskRoomDTO.password)
                taskRoomDao.upsertTaskRoom(roomToSave)
                joinData.roomInfo.settings?.let { settingsDto ->
                    taskRoomSettingsDao.upsertSettings(settingsDto.toTaskRoomSettings(taskRoomId = roomId, syncState = SYNC_STATE.SYNCED))
                }

                // 2. Save Members & User Profiles
                joinData.members.forEach { memberItem ->
                    val memberEntity = memberItem.roomMemberInfo.copy(taskRoomId = roomId)
                        .toTaskRoomMember(syncState = SYNC_STATE.SYNCED)
                    taskRoomMemberDao.upsertMember(memberEntity)

                    memberItem.userInfo?.let { userSchema ->
                        roomUserDao.upsertUser(userSchema.toRoomUser(syncState = SYNC_STATE.SYNCED))
                    }
                }

                // 3. Save Tasks for Room
                joinData.tasks.forEach { taskItem ->
                    if (taskItem.isDeleted) {
                        taskForRoomDao.deleteTaskForRoomById(taskItem.id)
                    } else {
                        taskForRoomDao.upsertTaskForRoom(taskItem.toTaskForRoom(roomId = roomId, syncState = SYNC_STATE.SYNCED))
                    }
                }

                // 4. Save Task Completions
                joinData.taskCompletions.forEach { completionItem ->
                    if (completionItem.isDeleted) {
                        taskCompletionForRoomDao.deleteTaskCompletionForRoomById(completionItem.taskForRoomId)
                    } else {
                        taskCompletionForRoomDao.upsertTaskCompletionForRoom(
                            completionItem.toTaskCompletionForRoom(roomId = roomId, syncState = SYNC_STATE.SYNCED)
                        )
                    }
                }

                // 5. Save Task Assignees
                joinData.taskAssignees.forEach { assigneeItem ->
                    taskAssigneeForRoomDao.upsertAssignee(
                        assigneeItem.toTaskAssigneeForRoom(roomId = roomId, syncState = SYNC_STATE.SYNCED)
                    )
                }

                Log.d("JoinRoomUseCase", "Saved all room data for $roomId locally in SQLite DB")
                Result.success(roomToSave)
            } else {
                val error = response.exceptionOrNull() ?: Exception("Failed to join room on server")
                Log.w("JoinRoomUseCase", "Backend failed to join room: ${error.message}")
                Result.failure(error)
            }
        } catch (e: Exception) {
            Log.e("JoinRoomUseCase", "Error executing JoinRoomUseCase: ${e.message}", e)
            Result.failure(e)
        }
    }
}
