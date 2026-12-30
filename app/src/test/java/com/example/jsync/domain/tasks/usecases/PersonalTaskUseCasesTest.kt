package com.example.jsync.domain.tasks.usecases

import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.models.TaskDTO
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo
import com.example.jsync.domain.tasks.repos.TaskRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PersonalTaskUseCasesTest {

    private lateinit var taskDao: TaskDao
    private lateinit var taskCompletionDao: TaskCompletionDao
    private lateinit var taskRepository: TaskRepository
    private lateinit var taskCompletionRepo: TaskCompletionRepo
    private lateinit var syncSchedular: SyncSchedular
    private lateinit var prefDatastore: prefDatastore
    private lateinit var tokenAuthenticator: TokenAuthenticator

    @Before
    fun setUp() {
        taskDao = mockk(relaxed = true)
        taskCompletionDao = mockk(relaxed = true)
        taskRepository = mockk()
        taskCompletionRepo = mockk()
        syncSchedular = mockk(relaxed = true)
        prefDatastore = mockk(relaxed = true)
        tokenAuthenticator = mockk(relaxed = true)

        every { prefDatastore.userId } returns flowOf("user-1")
        every { prefDatastore.getToBeDeletedTasks() } returns flowOf(emptySet())
    }

    private fun sampleTask(
        id: String = "t1",
        version: Long = 1L,
        syncState: SYNC_STATE = SYNC_STATE.SYNCED
    ) = TaskEntity(
        id = id,
        taskName = "Buy Milk",
        userId = "user-1",
        dueAt = null,
        type = 1,
        priority = 1,
        hasDone = false,
        tags = "Home",
        updatedAt = 1000L,
        belongsToDate = 2000L,
        version = version,
        syncState = syncState
    )

    @Test
    fun addTask_whenHttpSucceeds_savesLocallyEnqueuesSyncThenCallsHttpAndMarksSynced() = runTest {
        coEvery { taskRepository.addTask(any()) } returns Result.success(true)
        val useCase = AddTaskUseCase(taskDao, syncSchedular, taskRepository, prefDatastore, tokenAuthenticator)

        val result = useCase.execute(sampleTask(version = 0L, syncState = SYNC_STATE.UNSYNCED))

        assertEquals(SYNC_STATE.TO_BE_CREATED, result.syncState)
        assertEquals(1L, result.version)
        assertEquals("user-1", result.userId)
        coVerifyOrder {
            taskDao.upsertTask(match { it.id == "t1" && it.syncState == SYNC_STATE.TO_BE_CREATED })
            syncSchedular.enqueueSync()
            taskRepository.addTask(match { it.id == "t1" && it.version == 1L })
            taskDao.markSyncedIfUnchanged(id = "t1", userId = "user-1", expectedVersion = 1L)
        }
    }

    @Test
    fun addTask_whenHttpFails_savesLocallyEnqueuesSyncAndLeavesPending() = runTest {
        coEvery { taskRepository.addTask(any()) } returns Result.failure(Exception("400 Bad Request"))
        val useCase = AddTaskUseCase(taskDao, syncSchedular, taskRepository, prefDatastore, tokenAuthenticator)

        useCase.execute(sampleTask())

        coVerify { taskDao.upsertTask(any()) }
        verify { syncSchedular.enqueueSync() }
        coVerify { taskRepository.addTask(any()) }
        coVerify(exactly = 0) { taskDao.markSyncedIfUnchanged(any(), any(), any()) }
    }

    @Test
    fun updateTask_whenExistingTaskIsSynced_incrementsVersionMarksToBeUpdatedEnqueuesSyncAndCallsHttpUpdate() = runTest {
        val existing = sampleTask(version = 3L, syncState = SYNC_STATE.SYNCED)
        coEvery { taskDao.getTaskById("t1") } returns existing
        coEvery { taskRepository.updateTask(any()) } returns Result.success(true)

        val useCase = UpdateTaskUseCase(taskDao, syncSchedular, taskRepository, prefDatastore, tokenAuthenticator)
        val updated = useCase.execute(existing.copy(taskName = "Updated"))

        assertEquals(4L, updated.version)
        assertEquals(SYNC_STATE.TO_BE_UPDATED, updated.syncState)
        coVerifyOrder {
            taskDao.upsertTask(match { it.version == 4L && it.syncState == SYNC_STATE.TO_BE_UPDATED })
            syncSchedular.enqueueSync()
            taskRepository.updateTask(match { it.version == 4L })
            taskDao.markSyncedIfUnchanged(id = "t1", userId = "user-1", expectedVersion = 4L)
        }
    }

    @Test
    fun updateTask_whenExistingTaskIsAlreadyUnsynced_preservesVersionAndCallsMatchingHttpEndpoint() = runTest {
        val offlineCreated = sampleTask(version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { taskDao.getTaskById("t1") } returns offlineCreated
        coEvery { taskRepository.addTask(any()) } returns Result.failure(Exception("400 Bad Request"))
        coEvery { taskRepository.updateTask(any()) } returns Result.failure(Exception("400 Bad Request"))

        val useCase = UpdateTaskUseCase(taskDao, syncSchedular, taskRepository, prefDatastore, tokenAuthenticator)
        val updated = useCase.execute(offlineCreated.copy(taskName = "Edited Offline"))

        assertEquals(1L, updated.version)
        assertEquals(SYNC_STATE.TO_BE_CREATED, updated.syncState)
        coVerify { taskRepository.addTask(match { it.version == 1L }) }

        val offlineUpdated = sampleTask(version = 4L, syncState = SYNC_STATE.TO_BE_UPDATED)
        coEvery { taskDao.getTaskById("t1") } returns offlineUpdated
        val updatedAgain = useCase.execute(offlineUpdated.copy(taskName = "Edited Offline Twice"))

        assertEquals(4L, updatedAgain.version)
        assertEquals(SYNC_STATE.TO_BE_UPDATED, updatedAgain.syncState)
        coVerify { taskRepository.updateTask(match { it.version == 4L }) }
    }

    @Test
    fun deleteTask_whenExistingTaskIsToBeCreated_deletesLocallyWithoutSyncOrHttp() = runTest {
        val localOnly = sampleTask(version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { taskDao.getTaskById("t1") } returns localOnly

        val useCase = DeleteTaskUseCase(taskDao, syncSchedular, taskRepository, prefDatastore, tokenAuthenticator)
        useCase.execute(localOnly)

        coVerify { taskDao.deleteTask(localOnly) }
        coVerify(exactly = 0) { taskRepository.deleteTask(any()) }
        verify(exactly = 0) { syncSchedular.enqueueSync() }
    }

    @Test
    fun deleteTask_whenExistingTaskIsSynced_incrementsVersionEnqueuesSyncCallsHttpAndDeletesLocally() = runTest {
        val synced = sampleTask(version = 2L, syncState = SYNC_STATE.SYNCED)
        coEvery { taskDao.getTaskById("t1") } returns synced
        coEvery { taskRepository.deleteTask("t1") } returns Result.success(true)

        val useCase = DeleteTaskUseCase(taskDao, syncSchedular, taskRepository, prefDatastore, tokenAuthenticator)
        useCase.execute(synced)

        coVerifyOrder {
            taskDao.upsertTask(match { it.version == 3L && it.syncState == SYNC_STATE.TO_BE_DELETED })
            prefDatastore.saveToBeDeletedTasks("t1")
            syncSchedular.enqueueSync()
            taskRepository.deleteTask("t1")
            taskDao.deleteTask(match { it.id == "t1" && it.version == 3L })
            prefDatastore.removeToBeDeletedTasks("t1")
        }
    }

    @Test
    fun deleteTask_whenExistingTaskIsToBeUpdated_preservesVersionWhenMarkingToBeDeleted() = runTest {
        val pendingUpdate = sampleTask(version = 5L, syncState = SYNC_STATE.TO_BE_UPDATED)
        coEvery { taskDao.getTaskById("t1") } returns pendingUpdate
        coEvery { taskRepository.deleteTask("t1") } returns Result.failure(Exception("400 Bad Request"))

        val useCase = DeleteTaskUseCase(taskDao, syncSchedular, taskRepository, prefDatastore, tokenAuthenticator)
        useCase.execute(pendingUpdate)

        coVerify { taskDao.upsertTask(match { it.version == 5L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
        coVerify { taskRepository.deleteTask("t1") }
        coVerify(exactly = 0) { taskDao.deleteTask(any()) }
    }

    @Test
    fun loadTasks_delegatesToTaskRepositoryGetTasks() = runTest {
        val dto = TaskDTO("t1", "Task", "user-1", null, 1, 1, false, "")
        coEvery { taskRepository.getTasks() } returns Result.success(listOf(dto))

        val useCase = LoadTasksUseCase(taskRepository)
        val result = useCase.loadTasks()

        assertTrue(result.isSuccess)
        assertEquals(listOf(dto), result.getOrNull())
    }

    @Test
    fun loadAllTasks_returnsAllAndDisplayableFlowsFromDao() = runTest {
        val tasks = listOf(sampleTask())
        every { taskDao.getAllTasks() } returns flowOf(tasks)
        every { taskDao.getDisplayableTasks("user-1") } returns flowOf(tasks)

        val useCase = LoadAllTasksUseCase(taskDao)

        assertEquals(tasks, useCase.execute().first())
        assertEquals(tasks, useCase.executeDisplayable("user-1").first())
    }

    @Test
    fun getTasksOfDate_queriesDaoUsingStartAndEndOfSelectedDay() = runTest {
        val date = 1797960000000L
        val start = timeHelper.getStartOfDay(date)
        val end = timeHelper.getEndOfDay(date)
        val tasks = listOf(sampleTask())
        every { taskDao.getTasksByDate("user-1", start, end) } returns flowOf(tasks)

        val useCase = GetTasksOfDateUseCase(taskDao)
        val result = useCase.execute(date, "user-1").first()

        assertEquals(tasks, result)
    }

    @Test
    fun loadTasksServer_appliesVersionConflictResolutionAndDeletesRemoteDeletedTasks() = runTest {
        every { prefDatastore.getToBeDeletedTasks() } returns flowOf(setOf("t_deleted", "t_pending_delete"))
        val remoteNewer = TaskDTO("t1", "Newer", "user-1", null, 1, 1, false, "", version = 3L)
        val remoteOlder = TaskDTO("t2", "Older", "user-1", null, 1, 1, false, "", version = 1L)
        val remoteDeleted = TaskDTO("t_deleted", "Deleted", "user-1", null, 1, 1, false, "", isDeleted = true)
        val skippedLocalDelete = TaskDTO("t_pending_delete", "Skip", "user-1", null, 1, 1, false, "", isDeleted = false)

        coEvery { taskRepository.getTasks() } returns Result.success(
            listOf(remoteNewer, remoteOlder, remoteDeleted, skippedLocalDelete)
        )
        coEvery { taskDao.getTaskById("t1") } returns sampleTask("t1", version = 2L)
        coEvery { taskDao.getTaskById("t2") } returns sampleTask("t2", version = 4L)

        val useCase = LoadTasksServerUseCase(taskRepository, taskDao, tokenAuthenticator, prefDatastore)
        useCase.execute {}

        coVerify { taskDao.upsertTask(match { it.id == "t1" && it.version == 3L }) }
        coVerify(exactly = 0) { taskDao.upsertTask(match { it.id == "t2" }) }
        coVerify(exactly = 0) { taskDao.upsertTask(match { it.id == "t_pending_delete" }) }
        coVerify { prefDatastore.removeToBeDeletedTasks("t_deleted") }
        coVerify { taskDao.deleteTask(match { it.id == "t_deleted" }) }
    }

    @Test
    fun retryTask_whenToBeCreatedAndDeleted_syncsWithRepoAndUpdatesLocalDao() = runTest {
        val created = sampleTask("t1", version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { taskRepository.addTask(any()) } returns Result.success(true)

        val useCase = RetryTaskUseCase(taskRepository, taskCompletionRepo, taskDao, taskCompletionDao, prefDatastore)
        useCase.execute(created)

        coVerify { taskDao.markSyncedIfUnchanged("t1", "user-1", 1L) }

        val deleted = sampleTask("t2", version = 2L, syncState = SYNC_STATE.TO_BE_DELETED)
        coEvery { taskRepository.deleteTask("t2") } returns Result.success(true)
        useCase.execute(deleted)

        coVerify { taskDao.deleteTask(deleted) }
        coVerify { prefDatastore.removeToBeDeletedTasks("t2") }
    }

    @Test
    fun retryTask_whenCompletionStateProvided_syncsCompletionWithServer() = runTest {
        val taskWithCompletion = sampleTask("t1", version = 1L, syncState = SYNC_STATE.TO_ADD_TASK_COMPLETION)
        val completion = TaskCompletion(taskId = "t1", completionDate = 5000L, version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { taskCompletionRepo.addTaskCompletionToServer(any()) } returns Result.success(true)

        val useCase = RetryTaskUseCase(taskRepository, taskCompletionRepo, taskDao, taskCompletionDao, prefDatastore)
        useCase.execute(taskWithCompletion, completion)

        coVerify { taskCompletionDao.markSyncedIfUnchanged("t1", 1L) }
    }

    @Test
    fun retryTask_whenServerReturnsStaleTaskError_updatesRoomQuietlyWithoutThrowing() = runTest {
        val task = sampleTask("t1", version = 1L, syncState = SYNC_STATE.TO_BE_UPDATED)
        val staleJson = """{"detail":{"error":"stale_task","data":{"id":"t1","task_name":"Server Task","user_id":"user-1","due_at":null,"type":1,"priority":1,"has_done":false,"tags":"","version":5}}}"""
        coEvery { taskRepository.updateTask(any()) } returns Result.failure(Exception(staleJson))

        val useCase = RetryTaskUseCase(taskRepository, taskCompletionRepo, taskDao, taskCompletionDao, prefDatastore)
        useCase.execute(task)

        coVerify { taskDao.upsertTask(match { it.id == "t1" && it.taskName == "Server Task" && it.version == 5L && it.syncState == SYNC_STATE.SYNCED }) }
    }
}
