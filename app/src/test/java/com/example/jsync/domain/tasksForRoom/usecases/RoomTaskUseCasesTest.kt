package com.example.jsync.domain.tasksForRoom.usecases

import androidx.room.withTransaction
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.models.TaskForRoomDTO
import com.example.jsync.data.models.TaskUnreadCount
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.Daos.TaskRoomSettingsDao
import com.example.jsync.data.room.JSyncDatabase
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.data.room.entities.TaskRoomMember
import com.example.jsync.data.room.entities.TaskRoomSettings
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RoomTaskUseCasesTest {

    private lateinit var taskForRoomRepo: TaskForRoomRepository
    private lateinit var taskForRoomDao: TaskForRoomDao
    private lateinit var taskAssigneeForRoomDao: TaskAssigneeForRoomDao
    private lateinit var discussionMessageDao: TaskForRoomDiscussionMessageDao
    private lateinit var taskRoomDao: TaskRoomDao
    private lateinit var taskRoomMemberDao: TaskRoomMemberDao
    private lateinit var taskRoomSettingsDao: TaskRoomSettingsDao
    private lateinit var dataStore: prefDatastore
    private lateinit var permissionGuard: RoomTaskPermissionGuard
    private lateinit var database: JSyncDatabase
    private lateinit var tokenAuthenticator: TokenAuthenticator
    private lateinit var syncSchedular: SyncSchedular

    @Before
    fun setUp() {
        taskForRoomRepo = mockk()
        taskForRoomDao = mockk(relaxed = true)
        taskAssigneeForRoomDao = mockk(relaxed = true)
        discussionMessageDao = mockk(relaxed = true)
        taskRoomDao = mockk(relaxed = true)
        taskRoomMemberDao = mockk(relaxed = true)
        taskRoomSettingsDao = mockk(relaxed = true)
        dataStore = mockk(relaxed = true)
        database = mockk(relaxed = true)
        tokenAuthenticator = mockk(relaxed = true)
        syncSchedular = mockk(relaxed = true)

        permissionGuard = RoomTaskPermissionGuard(
            taskRoomDao = taskRoomDao,
            taskRoomMemberDao = taskRoomMemberDao,
            taskRoomSettingsDao = taskRoomSettingsDao,
            dataStore = dataStore
        )

        // Default authorized creator/admin setup for existing happy-path tests
        every { dataStore.userId } returns flowOf("user1")
        coEvery { taskRoomDao.getTaskRoomById("room1") } returns TaskRoom(
            id = "room1",
            creatorId = "user1",
            title = "Test Room"
        )
        coEvery { taskRoomMemberDao.getMember("user1", "room1") } returns TaskRoomMember(
            memberId = "user1",
            taskRoomId = "room1",
            isAdmin = true
        )
        coEvery { taskRoomMemberDao.getMember("u2", "room1") } returns TaskRoomMember(
            memberId = "u2",
            taskRoomId = "room1",
            isAdmin = false
        )

        mockkStatic("androidx.room.RoomDatabaseKt")
        coEvery { database.withTransaction(any<suspend () -> Any?>()) } coAnswers {
            secondArg<suspend () -> Any?>().invoke()
        }
    }

    @After
    fun tearDown() {
        unmockkStatic("androidx.room.RoomDatabaseKt")
    }

    private fun sampleRoomTask(
        id: String = "rt1",
        roomId: String = "room1",
        version: Long = 1L,
        syncState: SYNC_STATE = SYNC_STATE.SYNCED,
        hasRead: Boolean = false
    ) = TaskForRoom(
        id = id,
        taskRoomId = roomId,
        taskName = "Room Task",
        context = "Details",
        creatorId = "user1",
        dueAt = null,
        type = 1,
        priority = 1,
        hasDone = false,
        tags = "",
        updatedAt = 1000L,
        belongsToDate = 1797960000000L,
        version = version,
        isDeleted = false,
        syncState = syncState,
        hasRead = hasRead
    )

    @Test
    fun addTaskForRoom_savesTaskAndAssigneesInTransactionEnqueuesSyncAndMarksSyncedOnHttpSuccess() = runTest {
        coEvery { taskForRoomRepo.addTaskForRoom(any()) } returns Result.success(true)
        val task = sampleRoomTask(version = 0L, syncState = SYNC_STATE.UNSYNCED, hasRead = false)
        val assignee = TaskAssigneeForRoom(taskRoomId = "room1", taskForRoomId = "rt1", assigneeId = "u2", assignedBy = "user1")

        val useCase = AddTaskForRoomUseCase(
            taskForRoomRepo, taskForRoomDao, taskAssigneeForRoomDao, database, tokenAuthenticator, syncSchedular, permissionGuard
        )
        val saved = useCase.execute(task, listOf(assignee))

        assertEquals(SYNC_STATE.TO_BE_CREATED, saved.syncState)
        assertEquals(1L, saved.version)
        assertEquals(true, saved.hasRead)
        coVerify { taskForRoomDao.upsertTaskForRoom(match { it.id == "rt1" && it.hasRead && it.syncState == SYNC_STATE.TO_BE_CREATED }) }
        coVerify { taskAssigneeForRoomDao.upsertAssignee(match { it.assigneeId == "u2" && it.syncState == SYNC_STATE.TO_BE_CREATED }) }
        verify { syncSchedular.enqueueSyncForRooms() }
        coVerify {
            taskForRoomRepo.addTaskForRoom(match { it.id == "rt1" && it.taskAssignees.size == 1 && it.taskAssignees[0].assigneeId == "u2" })
        }
        coVerify { taskForRoomDao.markSyncedIfUnchanged("rt1", 1L) }
        coVerify { taskAssigneeForRoomDao.markSyncedIfUnchanged("room1", "rt1", "u2", 1L) }
    }

    @Test
    fun addTaskForRoom_whenHttpFailsWithNonRetriableError_keepsLocalUnsyncedStateForWorkManager() = runTest {
        coEvery { taskForRoomRepo.addTaskForRoom(any()) } returns Result.failure(Exception("400 Bad Request"))
        val task = sampleRoomTask()

        val useCase = AddTaskForRoomUseCase(
            taskForRoomRepo, taskForRoomDao, taskAssigneeForRoomDao, database, tokenAuthenticator, syncSchedular, permissionGuard
        )
        useCase.execute(task)

        coVerify { taskForRoomDao.upsertTaskForRoom(any()) }
        verify { syncSchedular.enqueueSyncForRooms() }
        coVerify(exactly = 0) { taskForRoomDao.markSyncedIfUnchanged(any(), any()) }
    }

    @Test(expected = SecurityException::class)
    fun addTaskForRoom_whenNonAdminAndSettingsDisallow_throwsSecurityExceptionBeforeDbWrite() = runTest {
        every { dataStore.userId } returns flowOf("member2")
        coEvery { taskRoomDao.getTaskRoomById("room1") } returns TaskRoom(id = "room1", creatorId = "owner1", title = "Room")
        coEvery { taskRoomMemberDao.getMember("member2", "room1") } returns TaskRoomMember(
            memberId = "member2",
            taskRoomId = "room1",
            isAdmin = false
        )
        coEvery { taskRoomSettingsDao.getSettingsForRoom("room1") } returns TaskRoomSettings(
            taskRoomId = "room1",
            allowMembersToCreateTasks = false
        )

        val useCase = AddTaskForRoomUseCase(
            taskForRoomRepo, taskForRoomDao, taskAssigneeForRoomDao, database, tokenAuthenticator, syncSchedular, permissionGuard
        )
        try {
            useCase.execute(sampleRoomTask())
        } finally {
            coVerify(exactly = 0) { taskForRoomDao.upsertTaskForRoom(any()) }
            verify(exactly = 0) { syncSchedular.enqueueSyncForRooms() }
        }
    }

    @Test
    fun addTaskForRoom_whenNonAdminAndSettingsAllow_succeeds() = runTest {
        every { dataStore.userId } returns flowOf("member2")
        coEvery { taskRoomDao.getTaskRoomById("room1") } returns TaskRoom(id = "room1", creatorId = "owner1", title = "Room")
        coEvery { taskRoomMemberDao.getMember("member2", "room1") } returns TaskRoomMember(
            memberId = "member2",
            taskRoomId = "room1",
            isAdmin = false
        )
        coEvery { taskRoomSettingsDao.getSettingsForRoom("room1") } returns TaskRoomSettings(
            taskRoomId = "room1",
            allowMembersToCreateTasks = true
        )
        coEvery { taskForRoomRepo.addTaskForRoom(any()) } returns Result.success(true)

        val useCase = AddTaskForRoomUseCase(
            taskForRoomRepo, taskForRoomDao, taskAssigneeForRoomDao, database, tokenAuthenticator, syncSchedular, permissionGuard
        )
        val created = useCase.execute(sampleRoomTask())

        assertEquals(SYNC_STATE.TO_BE_CREATED, created.syncState)
        coVerify { taskForRoomDao.upsertTaskForRoom(any()) }
    }

    @Test
    fun updateTaskForRoom_whenSynced_incrementsVersionByOneSetsHasReadTrueAndCallsUpdateEndpoint() = runTest {
        val existing = sampleRoomTask(version = 2L, syncState = SYNC_STATE.SYNCED)
        coEvery { taskForRoomDao.getTaskForRoomById("rt1") } returns existing
        coEvery { taskForRoomRepo.updateTaskForRoom(any()) } returns Result.success(true)

        val useCase = UpdateTaskForRoomUseCase(
            taskForRoomRepo, taskForRoomDao, taskAssigneeForRoomDao, tokenAuthenticator, syncSchedular, permissionGuard
        )
        val updated = useCase.execute(existing.copy(taskName = "Edited"))

        assertEquals(3L, updated.version)
        assertEquals(SYNC_STATE.TO_BE_UPDATED, updated.syncState)
        assertEquals(true, updated.hasRead)
        coVerify { taskForRoomRepo.updateTaskForRoom(match { it.id == "rt1" && it.version == 3L }) }
        coVerify { taskForRoomDao.markSyncedIfUnchanged("rt1", 3L) }
    }

    @Test
    fun updateTaskForRoom_whenStillToBeCreated_preservesVersionLoadsAssigneesAndCallsAddEndpoint() = runTest {
        val existing = sampleRoomTask(version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        val assignee = TaskAssigneeForRoom(taskRoomId = "room1", taskForRoomId = "rt1", assigneeId = "u2", assignedBy = "user1")
        coEvery { taskForRoomDao.getTaskForRoomById("rt1") } returns existing
        coEvery { taskAssigneeForRoomDao.getAssigneesForTaskSync("rt1") } returns listOf(assignee)
        coEvery { taskForRoomRepo.addTaskForRoom(any()) } returns Result.success(true)

        val useCase = UpdateTaskForRoomUseCase(
            taskForRoomRepo, taskForRoomDao, taskAssigneeForRoomDao, tokenAuthenticator, syncSchedular, permissionGuard
        )
        val updated = useCase.execute(existing.copy(taskName = "Edited Offline"))

        assertEquals(1L, updated.version)
        assertEquals(SYNC_STATE.TO_BE_CREATED, updated.syncState)
        coVerify {
            taskForRoomRepo.addTaskForRoom(match { it.id == "rt1" && it.taskAssignees.size == 1 && it.taskAssignees[0].assigneeId == "u2" })
        }
        coVerify { taskForRoomDao.markSyncedIfUnchanged("rt1", 1L) }
        coVerify { taskAssigneeForRoomDao.markSyncedIfUnchanged("room1", "rt1", "u2", 1L) }
    }

    @Test(expected = SecurityException::class)
    fun updateTaskForRoom_whenNonAdminAndSettingsDisallow_throwsSecurityExceptionBeforeDbWrite() = runTest {
        every { dataStore.userId } returns flowOf("member2")
        coEvery { taskRoomDao.getTaskRoomById("room1") } returns TaskRoom(id = "room1", creatorId = "owner1", title = "Room")
        coEvery { taskRoomMemberDao.getMember("member2", "room1") } returns TaskRoomMember(
            memberId = "member2",
            taskRoomId = "room1",
            isAdmin = false
        )
        coEvery { taskRoomSettingsDao.getSettingsForRoom("room1") } returns TaskRoomSettings(
            taskRoomId = "room1",
            allowMembersToCreateTasks = false
        )

        val useCase = UpdateTaskForRoomUseCase(
            taskForRoomRepo, taskForRoomDao, taskAssigneeForRoomDao, tokenAuthenticator, syncSchedular, permissionGuard
        )
        try {
            useCase.execute(sampleRoomTask())
        } finally {
            coVerify(exactly = 0) { taskForRoomDao.upsertTaskForRoom(any()) }
        }
    }

    @Test
    fun deleteTaskForRoom_whenToBeCreated_deletesLocallyWithoutHttp() = runTest {
        val localOnly = sampleRoomTask(syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { taskForRoomDao.getTaskForRoomById("rt1") } returns localOnly

        val useCase = DeleteTaskForRoomUseCase(taskForRoomRepo, taskForRoomDao, tokenAuthenticator, syncSchedular, permissionGuard)
        useCase.execute(localOnly)

        coVerify { taskForRoomDao.deleteTaskForRoom(localOnly) }
        verify(exactly = 0) { syncSchedular.enqueueSyncForRooms() }
        coVerify(exactly = 0) { taskForRoomRepo.deleteTaskForRoom(any(), any(), any()) }
    }

    @Test
    fun deleteTaskForRoom_whenSyncedAndHttpSucceeds_incrementsVersionAndDeletesFromRoom() = runTest {
        val synced = sampleRoomTask(version = 2L, syncState = SYNC_STATE.SYNCED)
        coEvery { taskForRoomDao.getTaskForRoomById("rt1") } returns synced
        coEvery { taskForRoomRepo.deleteTaskForRoom("room1", "rt1", 3L) } returns Result.success(true)

        val useCase = DeleteTaskForRoomUseCase(taskForRoomRepo, taskForRoomDao, tokenAuthenticator, syncSchedular, permissionGuard)
        useCase.execute(synced)

        coVerify { taskForRoomDao.upsertTaskForRoom(match { it.version == 3L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
        coVerify { taskForRoomRepo.deleteTaskForRoom("room1", "rt1", 3L) }
        coVerify { taskForRoomDao.deleteTaskForRoom(match { it.id == "rt1" && it.version == 3L }) }
    }

    @Test
    fun deleteTaskForRoom_whenAlreadyToBeUpdated_preservesVersionWhenMarkingToBeDeleted() = runTest {
        val pendingUpdate = sampleRoomTask(version = 4L, syncState = SYNC_STATE.TO_BE_UPDATED)
        coEvery { taskForRoomDao.getTaskForRoomById("rt1") } returns pendingUpdate
        coEvery { taskForRoomRepo.deleteTaskForRoom("room1", "rt1", 4L) } returns Result.failure(Exception("404"))

        val useCase = DeleteTaskForRoomUseCase(taskForRoomRepo, taskForRoomDao, tokenAuthenticator, syncSchedular, permissionGuard)
        useCase.execute(pendingUpdate)

        coVerify { taskForRoomDao.upsertTaskForRoom(match { it.version == 4L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
    }

    @Test(expected = SecurityException::class)
    fun deleteTaskForRoom_whenNonAdminAndSettingsDisallow_throwsSecurityExceptionBeforeDelete() = runTest {
        every { dataStore.userId } returns flowOf("member2")
        coEvery { taskRoomDao.getTaskRoomById("room1") } returns TaskRoom(id = "room1", creatorId = "owner1", title = "Room")
        coEvery { taskRoomMemberDao.getMember("member2", "room1") } returns TaskRoomMember(
            memberId = "member2",
            taskRoomId = "room1",
            isAdmin = false
        )
        coEvery { taskRoomSettingsDao.getSettingsForRoom("room1") } returns TaskRoomSettings(
            taskRoomId = "room1",
            allowMembersToCreateTasks = false
        )

        val useCase = DeleteTaskForRoomUseCase(taskForRoomRepo, taskForRoomDao, tokenAuthenticator, syncSchedular, permissionGuard)
        try {
            useCase.execute(sampleRoomTask())
        } finally {
            coVerify(exactly = 0) { taskForRoomDao.deleteTaskForRoom(any()) }
            coVerify(exactly = 0) { taskForRoomDao.upsertTaskForRoom(any()) }
        }
    }

    @Test
    fun markAndUnmarkTaskForRoomCompletion_allowsRegularMemberEvenWhenSettingsDisallowTaskCreation() = runTest {
        every { dataStore.userId } returns flowOf("member2")
        coEvery { taskRoomDao.getTaskRoomById("room1") } returns TaskRoom(id = "room1", creatorId = "owner1", title = "Room")
        coEvery { taskRoomMemberDao.getMember("member2", "room1") } returns TaskRoomMember(
            memberId = "member2",
            taskRoomId = "room1",
            isAdmin = false
        )
        coEvery { taskRoomSettingsDao.getSettingsForRoom("room1") } returns TaskRoomSettings(
            taskRoomId = "room1",
            allowMembersToCreateTasks = false
        )

        val initial = sampleRoomTask(version = 1L, syncState = SYNC_STATE.SYNCED)
        coEvery { taskForRoomDao.getTaskForRoomById("rt1") } returns initial
        coEvery { taskForRoomRepo.updateTaskForRoom(any()) } returns Result.success(true)

        val useCase = MarkTaskForRoomCompletionUseCase(
            taskForRoomRepo, taskForRoomDao, taskAssigneeForRoomDao, tokenAuthenticator, syncSchedular, permissionGuard
        )

        val marked = useCase.markAsCompleted(initial)
        assertTrue(marked.hasDone)
        assertEquals(2L, marked.version)

        coEvery { taskForRoomDao.getTaskForRoomById("rt1") } returns marked.copy(syncState = SYNC_STATE.SYNCED)
        val unmarked = useCase.unmarkAsCompleted(marked)
        assertFalse(unmarked.hasDone)
        assertEquals(3L, unmarked.version)
    }

    @Test(expected = SecurityException::class)
    fun markAsCompleted_whenMemberWasRemoved_throwsSecurityException() = runTest {
        every { dataStore.userId } returns flowOf("removed2")
        coEvery { taskRoomDao.getTaskRoomById("room1") } returns TaskRoom(id = "room1", creatorId = "owner1", title = "Room")
        coEvery { taskRoomMemberDao.getMember("removed2", "room1") } returns TaskRoomMember(
            memberId = "removed2",
            taskRoomId = "room1",
            isAdmin = true,
            removedOn = 12345L
        )

        val useCase = MarkTaskForRoomCompletionUseCase(
            taskForRoomRepo, taskForRoomDao, taskAssigneeForRoomDao, tokenAuthenticator, syncSchedular, permissionGuard
        )
        useCase.markAsCompleted(sampleRoomTask())
    }

    @Test
    fun retryTaskForRoom_handlesCreatedUpdatedDeletedAndStaleConflict() = runTest {
        val useCase = RetryTaskForRoomUseCase(taskForRoomRepo, taskForRoomDao, tokenAuthenticator)

        val created = sampleRoomTask("t1", syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { taskForRoomRepo.addTaskForRoom(any()) } returns Result.success(true)
        useCase.execute(created)
        coVerify { taskForRoomDao.markSyncedIfUnchanged("t1", 1L) }

        val deleted = sampleRoomTask("t2", syncState = SYNC_STATE.TO_BE_DELETED)
        coEvery { taskForRoomRepo.deleteTaskForRoom("room1", "t2", 1L) } returns Result.success(true)
        useCase.execute(deleted)
        coVerify { taskForRoomDao.deleteTaskForRoom(deleted) }

        val stale = sampleRoomTask("t3", version = 1L, syncState = SYNC_STATE.TO_BE_UPDATED)
        val staleJson = """{"detail":{"error":"stale_task","data":{"id":"t3","roomId":"room1","taskName":"Server","createdBy":"user1","type":1,"priority":1,"version":6}}}"""
        coEvery { taskForRoomRepo.updateTaskForRoom(any()) } returns Result.failure(Exception(staleJson))
        useCase.execute(stale)
        coVerify { taskForRoomDao.upsertTaskForRoom(match { it.id == "t3" && it.version == 6L && it.syncState == SYNC_STATE.SYNCED }) }
    }

    @Test
    fun getTasksForRoom_returnsDaoFlowForRoom() = runTest {
        val list = listOf(sampleRoomTask())
        every { taskForRoomDao.getTasksForRoom("room1") } returns flowOf(list)

        val useCase = GetTasksForRoomUseCase(taskForRoomDao)
        assertEquals(list, useCase.execute("room1").first())
    }

    @Test
    fun loadTasksForRoomByDate_combinesTasksWithUnreadDiscussionMessageCounts() = runTest {
        val date = 1797960000000L
        val start = timeHelper.getStartOfDay(date)
        val end = timeHelper.getEndOfDay(date)
        val t1 = sampleRoomTask("rt1")
        val t2 = sampleRoomTask("rt2")
        every { taskForRoomDao.getTasksForRoomByDate("room1", start, end) } returns flowOf(listOf(t1, t2))
        every { discussionMessageDao.getUnreadMessageCountsByTask() } returns flowOf(
            listOf(TaskUnreadCount("rt1", 3))
        )

        val useCase = LoadTasksForRoomByDateUseCase(taskForRoomDao, discussionMessageDao)
        val result = useCase.execute("room1", date).first()

        assertEquals(2, result.size)
        assertEquals(3, result.first { it.task.id == "rt1" }.unreadMessagesCount)
        assertEquals(0, result.first { it.task.id == "rt2" }.unreadMessagesCount)
    }

    @Test
    fun loadTasksForRoomByDateServer_upsertsActiveWithHasReadFalseAndDeletesDeletedTasks() = runTest {
        val activeDto = TaskForRoomDTO(id = "rt1", taskRoomId = "room1", taskName = "Active", creatorId = "user1", type = 1, priority = 1, isDeleted = false)
        val deletedDto = TaskForRoomDTO(id = "rt2", taskRoomId = "room1", taskName = "Deleted", creatorId = "user1", type = 1, priority = 1, isDeleted = true)
        coEvery { taskForRoomRepo.loadTasksForRoomByDate("room1", 0L, 100L) } returns Result.success(listOf(activeDto, deletedDto))

        val useCase = LoadTasksForRoomByDateServerUseCase(taskForRoomRepo, taskForRoomDao, tokenAuthenticator)
        useCase.execute("room1", 0L, 100L)

        coVerify { taskForRoomDao.upsertTaskForRoom(match { it.id == "rt1" && !it.hasRead && it.syncState == SYNC_STATE.SYNCED }) }
        coVerify { taskForRoomDao.deleteTaskForRoomById("rt2") }
    }

    @Test
    fun getRoomCalendarDates_convertsUnreadAndAssignedTimestampsToLocalDateSets() = runTest {
        val zone = ZoneId.systemDefault()
        val d1 = LocalDate.of(2026, 12, 10)
        val d2 = LocalDate.of(2026, 12, 22)
        val d1Millis = d1.atStartOfDay(zone).toInstant().toEpochMilli()
        val d2Millis = d2.atStartOfDay(zone).toInstant().toEpochMilli()

        every { taskForRoomDao.getUnreadTaskDatesForRoom("room1") } returns flowOf(listOf(d1Millis))
        every { taskForRoomDao.getAssignedTaskDatesForRoom("room1", "user1") } returns flowOf(listOf(d2Millis))

        val useCase = GetRoomCalendarDatesUseCase(taskForRoomDao)
        val result = useCase.execute("room1", "user1").first()

        assertEquals(setOf(d1), result.unreadDates)
        assertEquals(setOf(d2), result.assignedDates)
    }
}
