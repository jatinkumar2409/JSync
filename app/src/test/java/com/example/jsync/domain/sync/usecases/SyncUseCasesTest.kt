package com.example.jsync.domain.sync.usecases

import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.models.PersonalSyncDataDTO
import com.example.jsync.data.models.RoomSyncDataDTO
import com.example.jsync.data.models.TaskCompletionDTO
import com.example.jsync.data.models.TaskDTO
import com.example.jsync.data.models.TaskForRoomDTO
import com.example.jsync.data.models.TaskForRoomDiscussionMessageDTO
import com.example.jsync.data.models.TaskRoomDTO
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.domain.sync.repos.SyncRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SyncUseCasesTest {

    private lateinit var syncRepository: SyncRepository
    private lateinit var tokenAuthenticator: TokenAuthenticator
    private lateinit var prefDatastore: prefDatastore

    private lateinit var taskDao: TaskDao
    private lateinit var taskCompletionDao: TaskCompletionDao

    private lateinit var taskRoomDao: TaskRoomDao
    private lateinit var taskForRoomDao: TaskForRoomDao
    private lateinit var taskCompletionForRoomDao: TaskCompletionForRoomDao
    private lateinit var taskAssigneeForRoomDao: TaskAssigneeForRoomDao
    private lateinit var taskRoomMemberDao: TaskRoomMemberDao
    private lateinit var roomUserDao: RoomUserDao
    private lateinit var taskRoomSettingsDao: TaskRoomSettingsDao
    private lateinit var taskForRoomDiscussionMessageDao: TaskForRoomDiscussionMessageDao

    @Before
    fun setUp() {
        syncRepository = mockk()
        tokenAuthenticator = mockk(relaxed = true)
        prefDatastore = mockk(relaxed = true)
        every { prefDatastore.getToBeDeletedTasks() } returns flowOf(emptySet())
        every { prefDatastore.getToBeDeletedTaskCompletions() } returns flowOf(emptySet())

        taskDao = mockk(relaxed = true)
        taskCompletionDao = mockk(relaxed = true)

        taskRoomDao = mockk(relaxed = true)
        taskForRoomDao = mockk(relaxed = true)
        taskCompletionForRoomDao = mockk(relaxed = true)
        taskAssigneeForRoomDao = mockk(relaxed = true)
        taskRoomMemberDao = mockk(relaxed = true)
        roomUserDao = mockk(relaxed = true)
        taskRoomSettingsDao = mockk(relaxed = true)
        taskForRoomDiscussionMessageDao = mockk(relaxed = true)
    }

    @Test
    fun syncPersonalTasks_whenRemoteVersionHigherAndDeleted_appliesConflictResolutionAndDeletes() = runTest {
        val remoteUpsert = TaskDTO(
            id = "t1",
            userId = "u1",
            taskName = "Remote Newer",
            dueAt = null,
            type = 1,
            priority = 1,
            hasDone = false,
            tags = "",
            version = 3L,
            isDeleted = false
        )
        val remoteStale = TaskDTO(
            id = "t2",
            userId = "u1",
            taskName = "Remote Older",
            dueAt = null,
            type = 1,
            priority = 1,
            hasDone = false,
            tags = "",
            version = 1L,
            isDeleted = false
        )
        val remoteDeleted = TaskDTO(
            id = "t3",
            userId = "u1",
            taskName = "Deleted Task",
            dueAt = null,
            type = 1,
            priority = 1,
            hasDone = false,
            tags = "",
            version = 2L,
            isDeleted = true
        )
        val remoteCompletion = TaskCompletionDTO(
            id = "c1",
            taskId = "t1",
            completionDate = 1000L,
            version = 2L,
            isDeleted = false
        )

        every { prefDatastore.getToBeDeletedTasks() } returns flowOf(setOf("t3"))
        coEvery { taskDao.getTaskById("t1") } returns TaskEntity(
            id = "t1", taskName = "Local", userId = "u1", dueAt = null, type = 1, priority = 1,
            hasDone = false, tags = "", updatedAt = 0L, version = 2L
        )
        coEvery { taskDao.getTaskById("t2") } returns TaskEntity(
            id = "t2", taskName = "Local Newer", userId = "u1", dueAt = null, type = 1, priority = 1,
            hasDone = false, tags = "", updatedAt = 0L, version = 5L
        )
        coEvery { taskCompletionDao.getTaskCompletionById("t1") } returns TaskCompletion(
            taskId = "t1", completionDate = 1000L, version = 1L
        )
        coEvery { syncRepository.syncPersonalTask(10L) } returns Result.success(
            PersonalSyncDataDTO(
                tasks = listOf(remoteUpsert, remoteStale, remoteDeleted),
                taskCompletions = listOf(remoteCompletion),
                maxSeq = 15L
            )
        )

        val useCase = SyncPersonalTasksUseCase(syncRepository, taskDao, taskCompletionDao, prefDatastore, tokenAuthenticator)
        val result = useCase.execute(sinceSeq = 10L)

        assertTrue(result.isSuccess)
        coVerify { taskDao.upsertTask(match { it.id == "t1" && it.version == 3L && it.syncState == SYNC_STATE.SYNCED }) }
        coVerify(exactly = 0) { taskDao.upsertTask(match { it.id == "t2" }) }
        coVerify { prefDatastore.removeToBeDeletedTasks("t3") }
        coVerify { taskDao.deleteTask(match { it.id == "t3" }) }
        coVerify { taskCompletionDao.upsertTaskCompletion(match { it.taskId == "t1" && it.syncState == SYNC_STATE.SYNCED }) }
    }

    @Test
    fun syncPersonalTasks_whenRepositoryFailsWithNonRetriableError_invokesOnErrorAndReturnsFailure() = runTest {
        coEvery { syncRepository.syncPersonalTask(0L) } returns Result.failure(Exception("404 Not Found"))

        val useCase = SyncPersonalTasksUseCase(syncRepository, taskDao, taskCompletionDao, prefDatastore, tokenAuthenticator)
        var capturedError: String? = null
        val result = useCase.execute(sinceSeq = 0L) { capturedError = it }

        assertTrue(result.isFailure)
        assertEquals("404 Not Found", capturedError)
    }

    @Test
    fun syncRooms_upsertsNewerRoomsTasksAndUnreadDiscussionMessagesAndDeletesRemovedItems() = runTest {
        val roomDto = TaskRoomDTO(id = "r1", creatorId = "u1", title = "Room", password = "pw", version = 2L, isDeleted = false)
        val taskDto = TaskForRoomDTO(
            id = "rt1", taskRoomId = "r1", taskName = "Room Task", creatorId = "u1",
            type = 1, priority = 1, version = 2L, isDeleted = false
        )
        val deletedTaskDto = TaskForRoomDTO(
            id = "rt2", taskRoomId = "r1", taskName = "Gone", creatorId = "u1",
            type = 1, priority = 1, version = 3L, isDeleted = true
        )
        val messageDto = TaskForRoomDiscussionMessageDTO(
            id = "m1", taskForRoomId = "rt1", memberId = "u2", message = "Hello", version = 2L, isDeleted = false
        )

        coEvery { taskRoomDao.getTaskRoomById("r1") } returns TaskRoom(id = "r1", creatorId = "u1", title = "Old", password = "", version = 1L)
        coEvery { taskForRoomDao.getTaskForRoomById("rt1") } returns null
        coEvery { taskForRoomDiscussionMessageDao.getMessageById("m1") } returns TaskForRoomDiscussionMessage(
            id = "m1", taskForRoomId = "rt1", memberId = "u2", message = "Old", version = 1L, hasRead = true
        )
        coEvery { syncRepository.syncRooms(5L) } returns Result.success(
            RoomSyncDataDTO(
                rooms = listOf(roomDto),
                tasksForRoom = listOf(taskDto, deletedTaskDto),
                taskDiscussionMessages = listOf(messageDto),
                maxSeq = 10L
            )
        )

        val useCase = SyncRoomsUseCase(
            syncRepository, taskRoomDao, taskForRoomDao, taskCompletionForRoomDao,
            taskAssigneeForRoomDao, taskRoomMemberDao, roomUserDao, taskRoomSettingsDao,
            taskForRoomDiscussionMessageDao, prefDatastore, tokenAuthenticator
        )
        val result = useCase.execute(sinceSeq = 5L)

        assertTrue(result.isSuccess)
        coVerify { taskRoomDao.upsertTaskRoom(match { it.id == "r1" && it.version == 2L && it.syncState == SYNC_STATE.SYNCED }) }
        coVerify { taskForRoomDao.upsertTaskForRoom(match { it.id == "rt1" && !it.hasRead && it.syncState == SYNC_STATE.SYNCED }) }
        coVerify { taskForRoomDao.deleteTaskForRoomById("rt2") }
        coVerify {
            taskForRoomDiscussionMessageDao.upsertMessage(
                match { it.id == "m1" && !it.hasRead && it.syncState == SYNC_STATE.SYNCED }
            )
        }
    }

    @Test
    fun syncRooms_whenRepositoryFailsWithNonRetriableError_invokesOnErrorAndReturnsFailure() = runTest {
        coEvery { syncRepository.syncRooms(0L) } returns Result.failure(Exception("403 Forbidden"))

        val useCase = SyncRoomsUseCase(
            syncRepository, taskRoomDao, taskForRoomDao, taskCompletionForRoomDao,
            taskAssigneeForRoomDao, taskRoomMemberDao, roomUserDao, taskRoomSettingsDao,
            taskForRoomDiscussionMessageDao, prefDatastore, tokenAuthenticator
        )
        var capturedError: String? = null
        val result = useCase.execute(sinceSeq = 0L) { capturedError = it }

        assertTrue(result.isFailure)
        assertEquals("403 Forbidden", capturedError)
    }
}
