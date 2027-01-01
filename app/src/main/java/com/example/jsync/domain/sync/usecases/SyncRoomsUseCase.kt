package com.example.jsync.domain.sync.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.toRoomUser
import com.example.jsync.core.helpers.toTaskAssigneeForRoom
import com.example.jsync.core.helpers.toTaskCompletionForRoom
import com.example.jsync.core.helpers.toTaskForRoom
import com.example.jsync.core.helpers.toTaskForRoomDiscussionMessage
import com.example.jsync.core.helpers.toTaskRoom
import com.example.jsync.core.helpers.toTaskRoomMember
import com.example.jsync.core.helpers.toTaskRoomSettings
import com.example.jsync.data.models.RoomSyncDataDTO
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.domain.sync.repos.SyncRepository

class SyncRoomsUseCase(
    private val syncRepository: SyncRepository,
    private val taskRoomDao: TaskRoomDao,
    private val taskForRoomDao: TaskForRoomDao,
    private val taskCompletionForRoomDao: TaskCompletionForRoomDao,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val roomUserDao: RoomUserDao,
    private val taskRoomSettingsDao: TaskRoomSettingsDao,
    private val taskForRoomDiscussionMessageDao: TaskForRoomDiscussionMessageDao,
    private val prefDatastore: prefDatastore,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(
        sinceSeq: Long,
        onError: (String) -> Unit = {}
    ): Result<RoomSyncDataDTO> {
        return try {
            Log.d("SyncRoomsUseCase", "Starting syncRooms with sinceSeq=$sinceSeq")

            val syncResult = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                syncRepository.syncRooms(sinceSeq)
            }

            syncResult.onSuccess { data ->
                applyRoomData(data)
            }.onFailure { error ->
                Log.e("SyncRoomsUseCase", "Failed to sync room data: ${error.message}", error)
                onError(error.message ?: "Failed to sync room data")
            }

            syncResult
        } catch (e: Exception) {
            Log.e("SyncRoomsUseCase", "Error executing SyncRoomsUseCase: ${e.message}", e)
            onError(e.message ?: "Error syncing room data")
            Result.failure(e)
        }
    }

    suspend fun applyRoomData(data: RoomSyncDataDTO) {
        // Process Rooms
        data.rooms.forEach { remoteRoomDto ->
            if (remoteRoomDto.isDeleted) {
                taskRoomDao.upsertTaskRoom(remoteRoomDto.toTaskRoom(SYNC_STATE.SYNCED))
                taskRoomSettingsDao.deleteSettingsByRoomId(remoteRoomDto.id)
            } else {
                val localRoom = taskRoomDao.getTaskRoomById(remoteRoomDto.id)
                if (localRoom == null || remoteRoomDto.version >= localRoom.version) {
                    taskRoomDao.upsertTaskRoom(remoteRoomDto.toTaskRoom(SYNC_STATE.SYNCED))
                    remoteRoomDto.settings?.let { settingsDto ->
                        taskRoomSettingsDao.upsertSettings(settingsDto.toTaskRoomSettings(taskRoomId = remoteRoomDto.id, syncState = SYNC_STATE.SYNCED))
                    }
                }
            }
        }

        // Process Tasks for Rooms
        data.tasksForRoom.forEach { remoteTaskDto ->
            if (remoteTaskDto.isDeleted) {
                taskForRoomDao.deleteTaskForRoomById(remoteTaskDto.id)
            } else {
                val localTask = taskForRoomDao.getTaskForRoomById(remoteTaskDto.id)
                if (localTask == null || remoteTaskDto.version > localTask.version || (remoteTaskDto.version == localTask.version && localTask.syncState != SYNC_STATE.SYNCED)) {
                    val hasRead = resolveSyncedHasRead(
                        localVersion = localTask?.version,
                        localSyncState = localTask?.syncState,
                        localHasRead = localTask?.hasRead,
                        remoteVersion = remoteTaskDto.version
                    )
                    taskForRoomDao.upsertTaskForRoom(
                        remoteTaskDto.toTaskForRoom(
                            syncState = SYNC_STATE.SYNCED,
                            hasRead = hasRead
                        )
                    )
                }
            }
        }

        // Process Task Completions for Rooms
        data.taskCompletionsForRoom.forEach { remoteCompletionDto ->
            if (remoteCompletionDto.isDeleted) {
                taskCompletionForRoomDao.deleteTaskCompletionForRoomById(remoteCompletionDto.taskForRoomId)
            } else {
                val localCompletion = taskCompletionForRoomDao.getTaskCompletionForRoomById(remoteCompletionDto.taskForRoomId)
                if (localCompletion == null || remoteCompletionDto.version >= localCompletion.version) {
                    taskCompletionForRoomDao.upsertTaskCompletionForRoom(remoteCompletionDto.toTaskCompletionForRoom(SYNC_STATE.SYNCED))
                }
            }
        }

        // Process Task Assignments for Rooms
        data.taskAssignments.forEach { remoteAssigneeDto ->
            val localAssignee = taskAssigneeForRoomDao.getAssignee(remoteAssigneeDto.roomId, remoteAssigneeDto.taskForRoomId, remoteAssigneeDto.assigneeId)
            if (localAssignee == null || remoteAssigneeDto.version >= localAssignee.version) {
                taskAssigneeForRoomDao.upsertAssignee(remoteAssigneeDto.toTaskAssigneeForRoom(SYNC_STATE.SYNCED))
            }
        }

        // Process Room Members & User Profiles
        data.roomMembers.forEach { memberItem ->
            val remoteMemberDto = memberItem.roomMemberInfo
            if (remoteMemberDto.removedOn != null) {
                taskRoomMemberDao.deleteMemberByIds(remoteMemberDto.memberId, remoteMemberDto.taskRoomId)
            } else {
                val localMember = taskRoomMemberDao.getMember(remoteMemberDto.memberId, remoteMemberDto.taskRoomId)
                if (localMember == null || remoteMemberDto.version >= localMember.version) {
                    taskRoomMemberDao.upsertMember(remoteMemberDto.toTaskRoomMember(SYNC_STATE.SYNCED))
                }
            }

            // Upsert user profile into roomUserDao if user_info is provided
            memberItem.userInfo?.let { userSchema ->
                roomUserDao.upsertUser(userSchema.toRoomUser(SYNC_STATE.SYNCED))
            }
        }

        // Process Task Discussion Messages
        data.taskDiscussionMessages.forEach { remoteMsgDto ->
            if (remoteMsgDto.isDeleted) {
                taskForRoomDiscussionMessageDao.getMessageById(remoteMsgDto.id)?.let { msgEntity ->
                    taskForRoomDiscussionMessageDao.deleteMessage(msgEntity)
                }
            } else {
                val localMsg = taskForRoomDiscussionMessageDao.getMessageById(remoteMsgDto.id)
                if (localMsg == null || remoteMsgDto.version > localMsg.version || (remoteMsgDto.version == localMsg.version && localMsg.syncState != SYNC_STATE.SYNCED)) {
                    val hasRead = resolveSyncedHasRead(
                        localVersion = localMsg?.version,
                        localSyncState = localMsg?.syncState,
                        localHasRead = localMsg?.hasRead,
                        remoteVersion = remoteMsgDto.version
                    )
                    taskForRoomDiscussionMessageDao.upsertMessage(
                        remoteMsgDto.toTaskForRoomDiscussionMessage(
                            syncState = SYNC_STATE.SYNCED,
                            hasRead = hasRead
                        )
                    )
                }
            }
        }
    }

    private fun resolveSyncedHasRead(
        localVersion: Long?,
        localSyncState: SYNC_STATE?,
        localHasRead: Boolean?,
        remoteVersion: Long
    ): Boolean {
        return if (
            localVersion != null &&
            remoteVersion == localVersion &&
            localSyncState == SYNC_STATE.SYNCED
        ) {
            localHasRead ?: false
        } else {
            false
        }
    }
}
