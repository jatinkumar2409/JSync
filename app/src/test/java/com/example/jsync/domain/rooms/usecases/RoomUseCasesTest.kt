package com.example.jsync.domain.rooms.usecases

import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.data.models.JoinMemberMessage
import com.example.jsync.data.models.JoinRoomTaskItemDTO
import com.example.jsync.data.models.JoinRoomsResponseDTO
import com.example.jsync.data.models.JoinTaskRoomDTO
import com.example.jsync.data.models.RoomMemberWithUserInfoDTO
import com.example.jsync.data.models.RoomUnreadCount
import com.example.jsync.data.models.TaskRoomDTO
import com.example.jsync.data.models.TaskRoomMemberDTO
import com.example.jsync.data.models.UserSchemaDTO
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
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RoomUseCasesTest {

    private lateinit var roomsRepository: RoomsRepository
    private lateinit var taskRoomDao: TaskRoomDao
    private lateinit var taskRoomMemberDao: TaskRoomMemberDao
    private lateinit var roomUserDao: RoomUserDao
    private lateinit var taskForRoomDao: TaskForRoomDao
    private lateinit var taskCompletionForRoomDao: TaskCompletionForRoomDao
    private lateinit var taskAssigneeForRoomDao: TaskAssigneeForRoomDao
    private lateinit var taskRoomSettingsDao: TaskRoomSettingsDao
    private lateinit var tokenAuthenticator: TokenAuthenticator

    @Before
    fun setUp() {
        roomsRepository = mockk()
        taskRoomDao = mockk(relaxed = true)
        taskRoomMemberDao = mockk(relaxed = true)
        roomUserDao = mockk(relaxed = true)
        taskForRoomDao = mockk(relaxed = true)
        taskCompletionForRoomDao = mockk(relaxed = true)
        taskAssigneeForRoomDao = mockk(relaxed = true)
        taskRoomSettingsDao = mockk(relaxed = true)
        tokenAuthenticator = mockk(relaxed = true)
    }

    @Test
    fun addRoom_whenServerSucceeds_savesSyncedRoomAndCreatorAsAdminMember() = runTest {
        coEvery { roomsRepository.createRoom(any()) } returns Result.success(true)
        val room = TaskRoom(id = "r1", creatorId = "u1", title = "Team Room", password = "pw")

        val useCase = AddRoomUseCase(taskRoomDao, taskRoomMemberDao, roomsRepository, tokenAuthenticator)
        val result = useCase.execute(room)

        assertTrue(result.isSuccess)
        assertEquals(SYNC_STATE.SYNCED, result.getOrNull()?.syncState)
        coVerify { taskRoomDao.upsertTaskRoom(match { it.id == "r1" && it.syncState == SYNC_STATE.SYNCED }) }
        coVerify {
            taskRoomMemberDao.upsertMember(
                match { it.memberId == "u1" && it.taskRoomId == "r1" && it.isAdmin && it.syncState == SYNC_STATE.SYNCED }
            )
        }
    }

    @Test
    fun addRoom_whenServerFailsWithNonRetriableError_returnsFailureWithoutSavingLocally() = runTest {
        coEvery { roomsRepository.createRoom(any()) } returns Result.failure(Exception("400 Bad Request"))
        val room = TaskRoom(id = "r1", creatorId = "u1", title = "Team Room", password = "pw")

        val useCase = AddRoomUseCase(taskRoomDao, taskRoomMemberDao, roomsRepository, tokenAuthenticator)
        val result = useCase.execute(room)

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { taskRoomDao.upsertTaskRoom(any()) }
        coVerify(exactly = 0) { taskRoomMemberDao.upsertMember(any()) }
    }

    @Test
    fun joinRoom_whenServerReturnsRoomDetails_persistsRoomMembersUsersTasksAndDeletesDeletedTasks() = runTest {
        val response = JoinRoomsResponseDTO(
            roomInfo = TaskRoomDTO(id = "r1", creatorId = "u1", title = "Joined Room", password = "pw"),
            members = listOf(
                RoomMemberWithUserInfoDTO(
                    roomMemberInfo = TaskRoomMemberDTO(memberId = "u2", taskRoomId = ""),
                    userInfo = UserSchemaDTO(id = "u2", name = "Bob", email = "bob@test.com")
                )
            ),
            tasks = listOf(
                JoinRoomTaskItemDTO(id = "t1", taskRoomId = "r1", taskName = "Active Task", isDeleted = false),
                JoinRoomTaskItemDTO(id = "t2", taskRoomId = "r1", taskName = "Deleted Task", isDeleted = true)
            )
        )
        coEvery { roomsRepository.joinRoom(any()) } returns Result.success(response)

        val useCase = JoinRoomUseCase(
            roomsRepository, taskRoomDao, taskRoomMemberDao, roomUserDao,
            taskForRoomDao, taskCompletionForRoomDao, taskAssigneeForRoomDao,
            taskRoomSettingsDao, tokenAuthenticator
        )
        val result = useCase.execute(JoinTaskRoomDTO(roomId = "r1", password = "pw"))

        assertTrue(result.isSuccess)
        coVerify { taskRoomDao.upsertTaskRoom(match { it.id == "r1" && it.syncState == SYNC_STATE.SYNCED }) }
        coVerify { taskRoomMemberDao.upsertMember(match { it.memberId == "u2" && it.taskRoomId == "r1" }) }
        coVerify { roomUserDao.upsertUser(match { it.userId == "u2" && it.name == "Bob" }) }
        coVerify { taskForRoomDao.upsertTaskForRoom(match { it.id == "t1" && it.syncState == SYNC_STATE.SYNCED }) }
        coVerify { taskForRoomDao.deleteTaskForRoomById("t2") }
    }

    @Test
    fun joinMemberInRoom_whenMessageIncludesUser_savesMemberAndUserProfile() = runTest {
        val useCase = JoinMemberInRoomUseCase(taskRoomMemberDao, roomUserDao)
        val message = JoinMemberMessage(
            taskRoomId = "r1",
            member = TaskRoomMemberDTO(memberId = "u3", taskRoomId = ""),
            user = UserSchemaDTO(id = "u3", name = "Carol", email = "carol@test.com")
        )

        useCase.execute(message)

        coVerify { taskRoomMemberDao.upsertMember(match { it.memberId == "u3" && it.taskRoomId == "r1" && it.syncState == SYNC_STATE.SYNCED }) }
        coVerify { roomUserDao.upsertUser(match { it.userId == "u3" && it.email == "carol@test.com" }) }
    }

    @Test
    fun loadRooms_combinesJoinedRoomsWithRealTimeUnreadTaskCounts() = runTest {
        val rooms = listOf(
            TaskRoom(id = "r1", creatorId = "u1", title = "Room 1", password = ""),
            TaskRoom(id = "r2", creatorId = "u1", title = "Room 2", password = "")
        )
        every { taskRoomDao.getAllJoinedRooms() } returns flowOf(rooms)
        every { taskForRoomDao.getUnreadTaskCountsByRoom() } returns flowOf(
            listOf(RoomUnreadCount(taskRoomId = "r1", unreadCount = 4))
        )

        val useCase = LoadRoomsUseCase(taskRoomDao, taskForRoomDao)
        val result = useCase.execute().first()

        assertEquals(2, result.size)
        assertEquals(4, result.first { it.room.id == "r1" }.unreadTasksCount)
        assertEquals(0, result.first { it.room.id == "r2" }.unreadTasksCount)
    }

    @Test
    fun loadRoomsFromServer_whenSuccessful_upsertsAllSyncedRooms() = runTest {
        coEvery { roomsRepository.getJoinedRooms() } returns Result.success(
            listOf(TaskRoomDTO(id = "r1", creatorId = "u1", title = "Remote Room", password = "pw"))
        )

        val useCase = LoadRoomsFromServerUseCase(roomsRepository, taskRoomDao, tokenAuthenticator)
        useCase.execute()

        coVerify { taskRoomDao.upsertTaskRoom(match { it.id == "r1" && it.syncState == SYNC_STATE.SYNCED }) }
    }

    @Test
    fun loadRoomsFromServer_whenFails_invokesOnErrorCallback() = runTest {
        coEvery { roomsRepository.getJoinedRooms() } returns Result.failure(Exception("404 Rooms Not Found"))

        val useCase = LoadRoomsFromServerUseCase(roomsRepository, taskRoomDao, tokenAuthenticator)
        var errorMsg: String? = null
        useCase.execute { errorMsg = it }

        assertEquals("404 Rooms Not Found", errorMsg)
    }
}
