package com.example.jsync.domain.tasks.usecases

import com.example.jsync.JSyncApp
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.models.TaskCompletionDTO
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class PersonalCompletionAndWsUseCasesTest {

    private lateinit var taskCompletionDao: TaskCompletionDao
    private lateinit var taskCompletionRepo: TaskCompletionRepo
    private lateinit var syncSchedular: SyncSchedular
    private lateinit var webSocketsRepo: WebSocketsRepo
    private lateinit var prefDatastore: prefDatastore
    private lateinit var manageToken: manageToken
    private lateinit var tokenAuthenticator: TokenAuthenticator

    @Before
    fun setUp() {
        taskCompletionDao = mockk(relaxed = true)
        taskCompletionRepo = mockk()
        syncSchedular = mockk(relaxed = true)
        webSocketsRepo = mockk(relaxed = true)
        prefDatastore = mockk(relaxed = true)
        manageToken = mockk(relaxed = true)
        tokenAuthenticator = mockk(relaxed = true)
        mockkObject(JSyncApp)
    }

    @After
    fun tearDown() {
        unmockkObject(JSyncApp)
    }

    @Test
    fun addTaskCompletion_whenHttpSucceeds_savesLocallyEnqueuesSyncThenCallsHttpAndMarksSynced() = runTest {
        coEvery { taskCompletionRepo.addTaskCompletionToServer(any()) } returns Result.success(true)
        val completion = TaskCompletion(taskId = "t1", completionDate = 1000L, version = 0L, syncState = SYNC_STATE.TO_BE_CREATED)

        val useCase = AddTaskCompletionUseCase(taskCompletionDao, syncSchedular, taskCompletionRepo, tokenAuthenticator)
        useCase.execute(completion)

        coVerifyOrder {
            taskCompletionDao.upsertTaskCompletion(match { it.taskId == "t1" && it.version == 1L })
            syncSchedular.enqueueSync()
            taskCompletionRepo.addTaskCompletionToServer(match { it.taskId == "t1" && it.version == 1L })
            taskCompletionDao.markSyncedIfUnchanged(taskId = "t1", expectedVersion = 1L)
        }
    }

    @Test
    fun deleteTaskCompletion_whenToBeCreated_deletesLocallyAndEnqueuesSyncWithoutHttp() = runTest {
        val localOnly = TaskCompletion(taskId = "t1", completionDate = 1000L, version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { taskCompletionDao.getTaskCompletionById("t1") } returns localOnly

        val useCase = DeleteTaskCompletionUseCase(taskCompletionDao, syncSchedular, taskCompletionRepo, prefDatastore, tokenAuthenticator)
        useCase.execute(localOnly)

        coVerify { taskCompletionDao.deleteTaskCompletion(localOnly) }
        coVerify { prefDatastore.saveToBeDeletedTaskCompletions("t1") }
        verify { syncSchedular.enqueueSync() }
        coVerify(exactly = 0) { taskCompletionRepo.deleteTaskCompletionToServer(any()) }
    }

    @Test
    fun deleteTaskCompletion_whenSynced_incrementsVersionEnqueuesSyncCallsHttpAndDeletesLocally() = runTest {
        val synced = TaskCompletion(taskId = "t1", completionDate = 1000L, version = 2L, syncState = SYNC_STATE.SYNCED)
        coEvery { taskCompletionDao.getTaskCompletionById("t1") } returns synced
        coEvery { taskCompletionRepo.deleteTaskCompletionToServer("t1") } returns Result.success(true)

        val useCase = DeleteTaskCompletionUseCase(taskCompletionDao, syncSchedular, taskCompletionRepo, prefDatastore, tokenAuthenticator)
        useCase.execute(synced)

        coVerifyOrder {
            taskCompletionDao.upsertTaskCompletion(match { it.version == 3L && it.syncState == SYNC_STATE.TO_BE_DELETED })
            prefDatastore.saveToBeDeletedTaskCompletions("t1")
            syncSchedular.enqueueSync()
            taskCompletionRepo.deleteTaskCompletionToServer("t1")
            taskCompletionDao.deleteTaskCompletion(match { it.taskId == "t1" && it.version == 3L })
            prefDatastore.removeToBeDeletedTaskCompletions("t1")
        }
    }

    @Test
    fun deleteTaskCompletion_whenAlreadyToBeUpdated_preservesVersionWithoutIncrementing() = runTest {
        val pendingUpdate = TaskCompletion(taskId = "t1", completionDate = 1000L, version = 4L, syncState = SYNC_STATE.TO_BE_UPDATED)
        coEvery { taskCompletionDao.getTaskCompletionById("t1") } returns pendingUpdate
        coEvery { taskCompletionRepo.deleteTaskCompletionToServer("t1") } returns Result.failure(Exception("400 Bad Request"))

        val useCase = DeleteTaskCompletionUseCase(taskCompletionDao, syncSchedular, taskCompletionRepo, prefDatastore, tokenAuthenticator)
        useCase.execute(pendingUpdate)

        coVerify { taskCompletionDao.upsertTaskCompletion(match { it.version == 4L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
        coVerify { taskCompletionRepo.deleteTaskCompletionToServer("t1") }
        coVerify(exactly = 0) { taskCompletionDao.deleteTaskCompletion(any()) }
    }

    @Test
    fun loadTaskCompletions_queriesByDayRangeAndAllCompletions() = runTest {
        val date = 1797960000000L
        val start = timeHelper.getStartOfDay(date)
        val end = timeHelper.getEndOfDay(date)
        val completions = listOf(TaskCompletion("t1", date))
        every { taskCompletionDao.getTaskCompletionOfDate(start, end, "user-1") } returns flowOf(completions)
        every { taskCompletionDao.getAllTaskCompletions() } returns flowOf(completions)

        val useCase = LoadTaskCompletionsUseCase(taskCompletionDao)

        assertEquals(completions, useCase.executeOfDate(date, "user-1").first())
        assertEquals(completions, useCase.executeAll().first())
    }

    @Test
    fun loadTaskCompletionsServer_delegatesExecuteAllToRepo() = runTest {
        val dtos = listOf(TaskCompletionDTO("c1", "t1", 1000L))
        coEvery { taskCompletionRepo.loadTasksCompletion() } returns Result.success(dtos)

        val useCase = LoadTaskCompletionsServerUseCase(taskCompletionRepo)
        val allResult = useCase.executeAll()

        assertEquals(dtos, allResult.getOrNull())
    }

    @Test
    fun retryTaskCompletion_whenAddAndDeleteSucceed_updatesDaoAndClearsPendingDeletes() = runTest {
        val toAdd = TaskCompletion("t1", 1000L, version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { taskCompletionRepo.addTaskCompletionToServer(any()) } returns Result.success(true)

        val useCase = RetryTaskCompletionUseCase(taskCompletionRepo, taskCompletionDao, prefDatastore)
        useCase.execute(toAdd)

        coVerify { taskCompletionDao.markSyncedIfUnchanged("t1", 1L) }

        val toDelete = TaskCompletion("t2", 1000L, version = 2L, syncState = SYNC_STATE.TO_BE_DELETED)
        coEvery { taskCompletionRepo.deleteTaskCompletionToServer("t2") } returns Result.success(true)
        useCase.execute(toDelete)

        coVerify { taskCompletionDao.deleteTaskCompletion(toDelete) }
        coVerify { prefDatastore.removeToBeDeletedTaskCompletions("t2") }
    }

    @Test
    fun observeWebSocketState_exposesWebSocketsRepoStateFlow() = runTest {
        every { webSocketsRepo.websocketState } returns flowOf(WebsocketState.CONNECTED)
        val useCase = ObserveWebSocketStateUseCase(webSocketsRepo)

        assertEquals(WebsocketState.CONNECTED, useCase.execute().first())
    }
}
