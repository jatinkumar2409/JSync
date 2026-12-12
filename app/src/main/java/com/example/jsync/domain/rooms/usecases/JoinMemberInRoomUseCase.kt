package com.example.jsync.domain.rooms.usecases

import android.util.Log
import com.example.jsync.core.helpers.toRoomUser
import com.example.jsync.core.helpers.toTaskRoomMember
import com.example.jsync.data.models.JoinMemberMessage
import com.example.jsync.data.models.TaskRoomMemberDTO
import com.example.jsync.data.models.UserSchemaDTO
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.entities.SYNC_STATE

class JoinMemberInRoomUseCase(
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val roomUserDao: RoomUserDao
) {
    suspend fun execute(
        taskRoomId: String,
        memberDTO: TaskRoomMemberDTO,
        userDTO: UserSchemaDTO? = null
    ) {
        try {
            val targetRoomId = taskRoomId.ifBlank { memberDTO.taskRoomId }
            Log.d("JoinMemberInRoomUC", "Upserting member ${memberDTO.memberId} for room $targetRoomId")

            val memberEntity = memberDTO.copy(taskRoomId = targetRoomId)
                .toTaskRoomMember(syncState = SYNC_STATE.SYNCED)
            taskRoomMemberDao.upsertMember(memberEntity)

            if (userDTO != null) {
                Log.d("JoinMemberInRoomUC", "Upserting user profile ${userDTO.id} (${userDTO.email})")
                val roomUserEntity = userDTO.toRoomUser(syncState = SYNC_STATE.SYNCED)
                roomUserDao.upsertUser(roomUserEntity)
            }
        } catch (e: Exception) {
            Log.e("JoinMemberInRoomUC", "Error executing JoinMemberInRoomUseCase: ${e.message}", e)
            throw e
        }
    }

    suspend fun execute(message: JoinMemberMessage) {
        execute(
            taskRoomId = message.taskRoomId,
            memberDTO = message.member,
            userDTO = message.user
        )
    }
}
