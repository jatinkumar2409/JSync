package com.example.jsync.domain.tasksForRoom.usecases

import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.models.TaskCompletionForRoomDTO
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.data.room.entities.TaskRoomMember
import com.example.jsync.data.room.entities.TaskRoomSettings
import com.example.jsync.domain.tasksForRoom.repos.TaskCompletionForRoomRepository
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class RoomCompletionAndAssigneeUseCasesTest {

    private lateinit var completionRepo: TaskCompletionForRoomRepository
    private lateinit var completionDao: TaskCompletionForRoomDao
    private lateinit var roomRepo: TaskForRoomRepository
    private lateinit var assigneeDao: TaskAssigneeForRoomDao
    private lateinit var taskRoomDao: TaskRoomDao
    private lateinit var taskRoomMemberDao: TaskRoomMemberDao
    private lateinit var taskRoomSettingsDao: TaskRoomSettingsDao
    private lateinit var dataStore: prefDatastore
    private lateinit var permissionGuard: RoomTaskPermissionGuard
    private lateinit var tokenAuthenticator: TokenAuthenticator
    private lateinit var syncSchedular: SyncSchedular

    @Before
    fun setUp() {
        completionRepo = mockk()
        completionDao = mockk(relaxed = true)
        roomRepo = mockk()
        assigneeDao = mockk(relaxed = true)
        taskRoomDao = mockk(relaxed = true)
        taskRoomMemberDao = mockk(relaxed = true)
        taskRoomSettingsDao = mockk(relaxed = true)
        dataStore = mockk(relaxed = true)
        tokenAuthenticator = mockk(relaxed = true)
        syncSchedular = mockk(relaxed = true)

        permissionGuard = RoomTaskPermissionGuard(
            taskRoomDao = taskRoomDao,
            taskRoomMemberDao = taskRoomMemberDao,
            taskRoomSettingsDao = taskRoomSettingsDao,
            dataStore = dataStore
        )

        every { dataStore.userId } returns flowOf("u1")
        coEvery { taskRoomDao.getTaskRoomById("room1") } returns TaskRoom(id = "room1", creatorId = "u1", title = "Room")
        coEvery { taskRoomMemberDao.getMember("u1", "room1") } returns TaskRoomMember("u1", "room1", isAdmin = true)
        coEvery { taskRoomMemberDao.getMember("u2", "room1") } returns TaskRoomMember("u2", "room1", isAdmin = false)
    }

    @Test
    fun addTaskCompletionForRoom_savesLocallyEnqueuesSyncAndMarksSyncedOnHttpSuccess() = runTest {
        coEvery { completionRepo.addTaskCompletionForRoom(any()) } returns Result.success(true)
        val completion = TaskCompletionForRoom(taskForRoomId = "rt1", completedBy = "u1", completionDate = 1000L, version = 0L)

        val useCase = AddTaskCompletionForRoomUseCase(completionRepo, completionDao, tokenAuthenticator, syncSchedular)
        useCase.execute(completion)

        coVerify { completionDao.upsertTaskCompletionForRoom(match { it.version == 1L && it.syncState == SYNC_STATE.TO_BE_CREATED }) }
        verify { syncSchedular.enqueueSyncForRooms() }
        coVerify { completionDao.markSyncedIfUnchanged("rt1", 1L) }
    }

    @Test
    fun deleteTaskCompletionForRoom_whenToBeCreated_deletesLocallyWithoutHttp() = runTest {
        val localOnly = TaskCompletionForRoom(taskForRoomId = "rt1", syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { completionDao.getTaskCompletionForRoomById("rt1") } returns localOnly

        val useCase = DeleteTaskCompletionForRoomUseCase(completionRepo, completionDao, tokenAuthenticator, syncSchedular)
        useCase.execute(localOnly)

        coVerify { completionDao.deleteTaskCompletionForRoom(localOnly) }
        coVerify(exactly = 0) { completionRepo.deleteTaskCompletionForRoom(any(), any()) }
    }

    @Test
    fun deleteTaskCompletionForRoom_whenSynced_incrementsVersionAndDeletesAfterHttpSuccess() = runTest {
        val synced = TaskCompletionForRoom(taskForRoomId = "rt1", version = 2L, syncState = SYNC_STATE.SYNCED)
        coEvery { completionDao.getTaskCompletionForRoomById("rt1") } returns synced
        coEvery { completionRepo.deleteTaskCompletionForRoom("rt1", 3L) } returns Result.success(true)

        val useCase = DeleteTaskCompletionForRoomUseCase(completionRepo, completionDao, tokenAuthenticator, syncSchedular)
        useCase.execute(synced)

        coVerify { completionDao.upsertTaskCompletionForRoom(match { it.version == 3L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
        coVerify { completionDao.deleteTaskCompletionForRoom(match { it.taskForRoomId == "rt1" && it.version == 3L }) }
    }

    @Test
    fun deleteTaskCompletionForRoom_whenAlreadyUnsynced_preservesVersion() = runTest {
        val unsynced = TaskCompletionForRoom(taskForRoomId = "rt1", version = 5L, syncState = SYNC_STATE.TO_BE_UPDATED)
        coEvery { completionDao.getTaskCompletionForRoomById("rt1") } returns unsynced
        coEvery { completionRepo.deleteTaskCompletionForRoom("rt1", 5L) } returns Result.failure(Exception("404"))

        val useCase = DeleteTaskCompletionForRoomUseCase(completionRepo, completionDao, tokenAuthenticator, syncSchedular)
        useCase.execute(unsynced)

        coVerify { completionDao.upsertTaskCompletionForRoom(match { it.version == 5L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
    }

    @Test
    fun retryTaskCompletionForRoom_handlesCreateDeleteAndStaleConflict() = runTest {
        val useCase = RetryTaskCompletionForRoomUseCase(completionRepo, completionDao, tokenAuthenticator)

        val toCreate = TaskCompletionForRoom("rt1", version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { completionRepo.addTaskCompletionForRoom(any()) } returns Result.success(true)
        useCase.execute(toCreate)
        coVerify { completionDao.markSyncedIfUnchanged("rt1", 1L) }

        val toDelete = TaskCompletionForRoom("rt2", version = 2L, syncState = SYNC_STATE.TO_BE_DELETED)
        coEvery { completionRepo.deleteTaskCompletionForRoom("rt2", 2L) } returns Result.success(true)
        useCase.execute(toDelete)
        coVerify { completionDao.deleteTaskCompletionForRoom(toDelete) }

        val stale = TaskCompletionForRoom("rt3", version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        val staleJson = """{"detail":{"error":"stale","data":{"taskId":"rt3","completedBy":"u1","completionDate":1000,"version":4,"isDeleted":false}}}"""
        coEvery { completionRepo.addTaskCompletionForRoom(any()) } returns Result.failure(Exception(staleJson))
        useCase.execute(stale)
        coVerify { completionDao.upsertTaskCompletionForRoom(match { it.taskForRoomId == "rt3" && it.version == 4L && it.syncState == SYNC_STATE.SYNCED }) }
    }

    @Test
    fun loadTaskCompletionsForRoom_queriesByDateRangeAndAllRoomCompletions() = runTest {
        val date = 1797960000000L
        val start = timeHelper.getStartOfDay(date)
        val end = timeHelper.getEndOfDay(date)
        val items = listOf(TaskCompletionForRoom("rt1"))
        every { completionDao.getTaskCompletionsForRoomByDate("room1", start, end) } returns flowOf(items)
        every { completionDao.getTaskCompletionsForRoom("room1") } returns flowOf(items)

        val useCase = LoadTaskCompletionsForRoomUseCase(completionDao)

        assertEquals(items, useCase.executeOfDate("room1", date).first())
        assertEquals(items, useCase.executeAll("room1").first())
    }

    @Test
    fun loadTaskCompletionsForRoomServer_upsertsActiveAndDeletesDeletedCompletions() = runTest {
        val active = TaskCompletionForRoomDTO(taskForRoomId = "rt1", completionDate = 1000L, completedBy = "u1", version = 1L, isDeleted = false)
        val deleted = TaskCompletionForRoomDTO(taskForRoomId = "rt2", completionDate = 1000L, completedBy = "u1", version = 2L, isDeleted = true)
        coEvery { completionRepo.loadTaskCompletionsForRoom("room1", 0L, 100L) } returns Result.success(listOf(active, deleted))

        val useCase = LoadTaskCompletionsForRoomServerUseCase(completionRepo, completionDao, tokenAuthenticator)
        useCase.execute("room1", 0L, 100L)

        coVerify { completionDao.upsertTaskCompletionForRoom(match { it.taskForRoomId == "rt1" && it.syncState == SYNC_STATE.SYNCED }) }
        coVerify { completionDao.deleteTaskCompletionForRoomById("rt2") }
    }

    @Test
    fun assignUserToTask_savesLocallyEnqueuesSyncAndMarksSyncedOnHttpSuccess() = runTest {
        coEvery { roomRepo.assignUserToTask(any()) } returns Result.success(true)
        val assignee = TaskAssigneeForRoom(taskRoomId = "room1", taskForRoomId = "rt1", assigneeId = "u2", assignedBy = "u1", version = 0L)

        val useCase = AssignUserToTaskUseCase(roomRepo, assigneeDao, tokenAuthenticator, syncSchedular, permissionGuard)
        useCase.execute(assignee)

        coVerify { assigneeDao.upsertAssignee(match { it.version == 1L && it.syncState == SYNC_STATE.TO_BE_CREATED }) }
        verify { syncSchedular.enqueueSyncForRooms() }
        coVerify { assigneeDao.markSyncedIfUnchanged("room1", "rt1", "u2", 1L) }
    }

    @Test(expected = SecurityException::class)
    fun assignUserToTask_whenNonAdminAndAssignDisabled_throwsSecurityException() = runTest {
        every { dataStore.userId } returns flowOf("u2")
        coEvery { taskRoomDao.getTaskRoomById("room1") } returns TaskRoom(id = "room1", creatorId = "owner", title = "Room")
        coEvery { taskRoomSettingsDao.getSettingsForRoom("room1") } returns TaskRoomSettings("room1", allowMembersToAssignTasks = false)

        val useCase = AssignUserToTaskUseCase(roomRepo, assigneeDao, tokenAuthenticator, syncSchedular, permissionGuard)
        useCase.execute(TaskAssigneeForRoom("room1", "rt1", "u2", assignedBy = "u2"))
    }

    @Test
    fun removeTaskAssignment_handlesToBeCreatedSyncedAndUnsyncedStates() = runTest {
        val useCase = RemoveTaskAssignmentUseCase(roomRepo, assigneeDao, tokenAuthenticator, syncSchedular, permissionGuard)

        val localOnly = TaskAssigneeForRoom("room1", "rt1", "u2", syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { assigneeDao.getAssignee("room1", "rt1", "u2") } returns localOnly
        useCase.execute(localOnly)
        coVerify { assigneeDao.deleteAssignee(localOnly) }

        val synced = TaskAssigneeForRoom("room1", "rt1", "u3", version = 2L, syncState = SYNC_STATE.SYNCED)
        coEvery { assigneeDao.getAssignee("room1", "rt1", "u3") } returns synced
        coEvery { roomRepo.removeTaskAssignment("room1", "rt1", "u3") } returns Result.success(true)
        useCase.execute(synced)
        coVerify { assigneeDao.upsertAssignee(match { it.assigneeId == "u3" && it.version == 3L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
        coVerify { assigneeDao.deleteAssignee(match { it.assigneeId == "u3" && it.version == 3L }) }

        val alreadyUnsynced = TaskAssigneeForRoom("room1", "rt1", "u4", version = 5L, syncState = SYNC_STATE.TO_BE_UPDATED)
        coEvery { assigneeDao.getAssignee("room1", "rt1", "u4") } returns alreadyUnsynced
        coEvery { roomRepo.removeTaskAssignment("room1", "rt1", "u4") } returns Result.failure(Exception("404"))
        useCase.execute(alreadyUnsynced)
        coVerify { assigneeDao.upsertAssignee(match { it.assigneeId == "u4" && it.version == 5L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
    }

    @Test
    fun retryTaskAssigneeForRoom_handlesAssignRemoveAndStaleConflict() = runTest {
        val useCase = RetryTaskAssigneeForRoomUseCase(roomRepo, assigneeDao, tokenAuthenticator)

        val assign = TaskAssigneeForRoom("room1", "rt1", "u2", version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { roomRepo.assignUserToTask(any()) } returns Result.success(true)
        useCase.execute(assign)
        coVerify { assigneeDao.markSyncedIfUnchanged("room1", "rt1", "u2", 1L) }

        val remove = TaskAssigneeForRoom("room1", "rt1", "u3", version = 2L, syncState = SYNC_STATE.TO_BE_DELETED)
        coEvery { roomRepo.removeTaskAssignment("room1", "rt1", "u3") } returns Result.success(true)
        useCase.execute(remove)
        coVerify { assigneeDao.deleteAssignee(remove) }

        val stale = TaskAssigneeForRoom("room1", "rt1", "u4", version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        val staleJson = """{"detail":{"error":"stale","data":{"id":"a1","taskRoomId":"room1","taskForRoomId":"rt1","assigneeId":"u4","assignedBy":"u1","createdAt":1000,"version":3}}}"""
        coEvery { roomRepo.assignUserToTask(any()) } returns Result.failure(Exception(staleJson))
        useCase.execute(stale)
        coVerify { assigneeDao.upsertAssignee(match { it.assigneeId == "u4" && it.version == 3L && it.syncState == SYNC_STATE.SYNCED }) }
    }
}
