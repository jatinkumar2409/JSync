package com.example.jsync.domain.tasksForRoom.usecases

import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
import com.example.jsync.data.room.entities.TaskRoom
import kotlinx.coroutines.flow.first

/**
 * Enforces room membership and role/settings permission checks at the domain UseCase boundary.
 */
class RoomTaskPermissionGuard(
    private val taskRoomDao: TaskRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val taskRoomSettingsDao: TaskRoomSettingsDao,
    private val dataStore: prefDatastore
) {

    /**
     * Ensures the current user is an active member (or creator) of [roomId] and is either
     * an admin/creator or permitted by room settings (`allowMembersToCreateTasks`) to [action] tasks.
     */
    suspend fun requireCanManageTasks(roomId: String, action: String) {
        val context = loadMemberContext(roomId)
        if (!context.isAdmin) {
            val settings = taskRoomSettingsDao.getSettingsForRoom(roomId)
            if (settings?.allowMembersToCreateTasks != true) {
                throw SecurityException(
                    "You do not have permission to $action tasks in room '${context.room.title.ifBlank { roomId }}'."
                )
            }
        }
    }

    /**
     * Ensures the current user is an active member (or creator) of [roomId] and is either
     * an admin/creator or permitted by room settings (`allowMembersToAssignTasks`) to assign tasks.
     * When [targetAssigneeIds] are supplied, verifies each is an active member or creator of [roomId].
     */
    suspend fun requireCanAssignTasks(
        roomId: String,
        targetAssigneeIds: List<String> = emptyList()
    ) {
        val context = loadMemberContext(roomId)
        if (!context.isAdmin) {
            val settings = taskRoomSettingsDao.getSettingsForRoom(roomId)
            if (settings?.allowMembersToAssignTasks != true) {
                throw SecurityException(
                    "You do not have permission to assign tasks in room '${context.room.title.ifBlank { roomId }}'."
                )
            }
        }

        for (assigneeId in targetAssigneeIds) {
            if (assigneeId == context.room.creatorId) continue
            val assigneeMember = taskRoomMemberDao.getMember(assigneeId, roomId)
            if (assigneeMember == null || assigneeMember.removedOn != null) {
                throw IllegalArgumentException("User '$assigneeId' is not an active member of room '$roomId'.")
            }
        }
    }

    /**
     * Ensures the current user is authenticated and is an active member (or creator) of [roomId],
     * allowing completion toggling without requiring admin or task-management settings.
     */
    suspend fun requireActiveRoomMember(roomId: String): String {
        return loadMemberContext(roomId).userId
    }

    private suspend fun loadMemberContext(roomId: String): MemberContext {
        if (roomId.isBlank()) {
            throw IllegalArgumentException("Room ID is required.")
        }
        val userId = dataStore.userId.first().orEmpty()
        if (userId.isBlank()) {
            throw IllegalStateException("User is not authenticated.")
        }
        val room = taskRoomDao.getTaskRoomById(roomId)
        if (room == null || room.isDeleted) {
            throw IllegalStateException("Room not found.")
        }
        val member = taskRoomMemberDao.getMember(userId, roomId)
        val isCreator = room.creatorId == userId
        val isActiveMember = member != null && member.removedOn == null
        if (!isCreator && !isActiveMember) {
            throw SecurityException("You are not an active member of this room.")
        }
        val isAdmin = if (isCreator) true else member!!.isAdmin
        return MemberContext(
            userId = userId,
            room = room,
            isActiveMember = isActiveMember,
            isAdmin = isAdmin
        )
    }

    private data class MemberContext(
        val userId: String,
        val room: TaskRoom,
        val isActiveMember: Boolean,
        val isAdmin: Boolean
    )
}
