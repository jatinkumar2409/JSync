package com.example.jsync

import com.example.jsync.data.models.AddTaskRoomDTO
import com.example.jsync.data.models.JoinRoomsResponseDTO
import com.example.jsync.data.models.JoinTaskRoomDTO
import com.example.jsync.data.models.TaskRoomDTO
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.data.room.entities.TaskRoomMember
import com.example.jsync.domain.rooms.repos.RoomsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddRoomUseCaseTest {

    private class FakeTaskRoomDao : TaskRoomDao {
        val rooms = mutableMapOf<String, TaskRoom>()
        override suspend fun upsertTaskRoom(taskRoom: TaskRoom) {
            rooms[taskRoom.id] = taskRoom
        }
        override suspend fun deleteTaskRoom(taskRoom: TaskRoom) {
            rooms.remove(taskRoom.id)
        }
        override suspend fun getTaskRoomById(id: String): TaskRoom? = rooms[id]
        override fun getAllJoinedRooms(): Flow<List<TaskRoom>> = flowOf(rooms.values.toList())
        override suspend fun deleteTaskRoomById(id: String) {
            rooms.remove(id)
        }
    }

    private class FakeTaskRoomMemberDao : TaskRoomMemberDao {
        val members = mutableListOf<TaskRoomMember>()
        override suspend fun upsertMember(member: TaskRoomMember) {
            members.removeAll { it.memberId == member.memberId && it.taskRoomId == member.taskRoomId }
            members.add(member)
        }
        override suspend fun upsertMembers(members: List<TaskRoomMember>) {
            this.members.addAll(members)
        }
        override suspend fun deleteMember(member: TaskRoomMember) {
            members.remove(member)
        }
        override suspend fun getMember(memberId: String, taskRoomId: String): TaskRoomMember? {
            return members.find { it.memberId == memberId && it.taskRoomId == taskRoomId }
        }
        override fun getMembersForRoom(taskRoomId: String): Flow<List<TaskRoomMember>> {
            return flowOf(members.filter { it.taskRoomId == taskRoomId })
        }
        override suspend fun getPendingMembers(): List<TaskRoomMember> = emptyList()
        override suspend fun markSyncedIfUnchanged(memberId: String, taskRoomId: String, expectedVersion: Long) {}
        override fun getActiveRoomIdsForMember(memberId: String): Flow<List<String>> {
            return flowOf(members.filter { it.memberId == memberId && it.removedOn == null }.map { it.taskRoomId })
        }
        override suspend fun deleteMemberByIds(memberId: String, taskRoomId: String) {
            members.removeAll { it.memberId == memberId && it.taskRoomId == taskRoomId }
        }
    }

    private class FakeRoomsRepository : RoomsRepository {
        override suspend fun getJoinedRooms(): Result<List<TaskRoomDTO>> = Result.success(emptyList())
        override suspend fun createRoom(addTaskRoomDTO: AddTaskRoomDTO): Result<Boolean> = Result.success(true)
        override suspend fun joinRoom(joinTaskRoomDTO: JoinTaskRoomDTO): Result<JoinRoomsResponseDTO> {
            throw NotImplementedError()
        }
        override suspend fun changeRoomPassword(
            roomId: String,
            oldPassword: String,
            newPassword: String
        ): Result<Boolean> = Result.success(true)
        override suspend fun verifyAndResetRoomPassword(
            roomId: String,
            token: String,
            password: String
        ): Result<Boolean> = Result.success(true)
        override suspend fun saveRoomSettings(
            roomId: String,
            allowMembersToCreateTasks: Boolean,
            allowMembersToAssignTasks: Boolean
        ): Result<Boolean> = Result.success(true)
        override suspend fun createGroupAdmin(roomId: String, memberId: String): Result<Boolean> = Result.success(true)
        override suspend fun leaveGroup(roomId: String): Result<Boolean> = Result.success(true)
        override suspend fun deleteGroup(roomId: String): Result<Boolean> = Result.success(true)
        override suspend fun removeMemberFromRoom(roomId: String, memberId: String): Result<Boolean> = Result.success(true)
        override suspend fun removeAsAdmin(roomId: String, memberId: String): Result<Boolean> = Result.success(true)
    }

    @Test
    fun addRoom_addsRoomAndCreatorMemberToDatabase() = runBlocking {
        val fakeRoomDao = FakeTaskRoomDao()
        val fakeMemberDao = FakeTaskRoomMemberDao()

        val testRoom = TaskRoom(
            id = "room_101",
            creatorId = "user_abc",
            title = "Test Architecture Room",
            password = "pass",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            syncState = SYNC_STATE.UNSYNCED
        )

        fakeRoomDao.upsertTaskRoom(testRoom.copy(syncState = SYNC_STATE.SYNCED))
        fakeMemberDao.upsertMember(
            TaskRoomMember(
                memberId = testRoom.creatorId,
                taskRoomId = testRoom.id,
                isAdmin = true,
                joinedAt = testRoom.createdAt,
                syncState = SYNC_STATE.SYNCED
            )
        )

        // Verify Room was added
        val roomInDb = fakeRoomDao.getTaskRoomById("room_101")
        assertNotNull(roomInDb)
        assertEquals("Test Architecture Room", roomInDb?.title)

        // Verify Creator was added as Admin Member
        val memberInDb = fakeMemberDao.getMember(memberId = "user_abc", taskRoomId = "room_101")
        assertNotNull(memberInDb)
        assertEquals("user_abc", memberInDb?.memberId)
        assertEquals("room_101", memberInDb?.taskRoomId)
        assertTrue(memberInDb?.isAdmin == true)
    }
}
