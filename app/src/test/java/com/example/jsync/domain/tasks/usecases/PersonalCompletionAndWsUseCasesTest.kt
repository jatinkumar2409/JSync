package com.example.jsync.domain.tasks.usecases

import com.example.jsync.JSyncApp
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.models.DeleteTaskCompletionMessage
import com.example.jsync.data.models.PingMessage
import com.example.jsync.data.models.TaskCompletionDTO
import com.example.jsync.data.models.TaskCompletionMessage
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.websockets.impls.WebsocketState
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import io.mockk.coEvery
import io.mockk.coVerify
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PersonalCompletionAndWsUseCasesTest {

    private lateinit var taskCompletionDao: TaskCompletionDao
    private lateinit var taskCompletionRepo: TaskCompletionRepo
    private lateinit var syncSchedular: SyncSchedular
    private lateinit var webSocketsRepo: WebSocketsRepo
    private lateinit var prefDatastore: prefDatastore
    private lateinit var manageToken: manageToken

    @Before
    fun setUp() {
        taskCompletionDao = mockk(relaxed = true)
        taskCompletionRepo = mockk()
        syncSchedular = mockk(relaxed = true)
        webSocketsRepo = mockk(relaxed = true)
        prefDatastore = mockk(relaxed = true)
        manageToken = mockk(relaxed = true)
        mockkObject(JSyncApp)
    }

    @After
    fun tearDown() {
        unmockkObject(JSyncApp)
    }

    @Test
    fun addTaskCompletion_whenWebSocketConnected_savesWithMinimumVersionOneAndSendsWsAndEnqueuesSync() = runTest {
        every { webSocketsRepo.websocketState } returns flowOf(WebsocketState.CONNECTED)
        val completion = TaskCompletion(taskId = "t1", completionDate = 1000L, version = 0L, syncState = SYNC_STATE.TO_BE_CREATED)

        val useCase = AddTaskCompletionUseCase(taskCompletionDao, syncSchedular, webSocketsRepo)
        useCase.execute(completion)

        coVerify { taskCompletionDao.upsertTaskCompletion(match { it.taskId == "t1" && it.version == 1L }) }
        coVerify { webSocketsRepo.sendTask(match<TaskCompletionMessage> { it.taskCompletion.taskId == "t1" }) }
        verify { syncSchedular.enqueueSync() }
    }

    @Test
    fun deleteTaskCompletion_whenToBeCreated_deletesLocallyAndEnqueuesSync() = runTest {
        val localOnly = TaskCompletion(taskId = "t1", completionDate = 1000L, version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { taskCompletionDao.getTaskCompletionById("t1") } returns localOnly
        every { webSocketsRepo.websocketState } returns flowOf(WebsocketState.DISCONNECTED)

        val useCase = DeleteTaskCompletionUseCase(taskCompletionDao, syncSchedular, webSocketsRepo, prefDatastore)
        useCase.execute(localOnly)

        coVerify { taskCompletionDao.deleteTaskCompletion(localOnly) }
        coVerify { prefDatastore.saveToBeDeletedTaskCompletions("t1") }
        verify { syncSchedular.enqueueSync() }
    }

    @Test
    fun deleteTaskCompletion_whenSynced_incrementsVersionAndMarksToBeDeleted() = runTest {
        val synced = TaskCompletion(taskId = "t1", completionDate = 1000L, version = 2L, syncState = SYNC_STATE.SYNCED)
        coEvery { taskCompletionDao.getTaskCompletionById("t1") } returns synced
        every { webSocketsRepo.websocketState } returns flowOf(WebsocketState.CONNECTED)

        val useCase = DeleteTaskCompletionUseCase(taskCompletionDao, syncSchedular, webSocketsRepo, prefDatastore)
        useCase.execute(synced)

        coVerify { taskCompletionDao.upsertTaskCompletion(match { it.version == 3L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
        coVerify { webSocketsRepo.sendTask(match<DeleteTaskCompletionMessage> { it.taskCompletion.version == 3L }) }
    }

    @Test
    fun deleteTaskCompletion_whenAlreadyToBeUpdated_preservesVersionWithoutIncrementing() = runTest {
        val pendingUpdate = TaskCompletion(taskId = "t1", completionDate = 1000L, version = 4L, syncState = SYNC_STATE.TO_BE_UPDATED)
        coEvery { taskCompletionDao.getTaskCompletionById("t1") } returns pendingUpdate
        every { webSocketsRepo.websocketState } returns flowOf(WebsocketState.DISCONNECTED)

        val useCase = DeleteTaskCompletionUseCase(taskCompletionDao, syncSchedular, webSocketsRepo, prefDatastore)
        useCase.execute(pendingUpdate)

        coVerify { taskCompletionDao.upsertTaskCompletion(match { it.version == 4L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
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
    fun loadTaskCompletionsServer_delegatesExecuteOfDateAndExecuteAllToRepo() = runTest {
        val dtos = listOf(TaskCompletionDTO("c1", "t1", 1000L))
        coEvery { taskCompletionRepo.loadTaskCompletionOfDateFromServer(any(), any(), any()) } returns Unit
        coEvery { taskCompletionRepo.loadTasksCompletion() } returns Result.success(dtos)

        val useCase = LoadTaskCompletionsServerUseCase(taskCompletionRepo)
        useCase.executeOfDate(1000L, setOf("t2")) {}
        val allResult = useCase.executeAll()

        coVerify { taskCompletionRepo.loadTaskCompletionOfDateFromServer(setOf("t2"), 1000L, any()) }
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

    @Test
    fun connectTempWebSocket_whenAppInForegroundAndConnected_sendsViaPersistentWebSocket() = runTest {
        every { JSyncApp.isAppForeground } returns true
        every { webSocketsRepo.websocketState } returns flowOf(WebsocketState.CONNECTED)

        val useCase = ConnectTempWebSocketUseCase(manageToken, webSocketsRepo)
        val result = useCase.execute(PingMessage, "user-1")

        assertTrue(result.isSuccess)
        coVerify { webSocketsRepo.sendTask(PingMessage) }
    }

    @Test
    fun connectTempWebSocket_whenAppInForegroundAndDisconnected_returnsFailure() = runTest {
        every { JSyncApp.isAppForeground } returns true
        every { webSocketsRepo.websocketState } returns flowOf(WebsocketState.DISCONNECTED)

        val useCase = ConnectTempWebSocketUseCase(manageToken, webSocketsRepo)
        val result = useCase.execute(PingMessage, "user-1")

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { webSocketsRepo.sendTask(any()) }
    }

    @Test
    fun connectTempWebSocket_whenAppInBackgroundAndTokenNull_failsBeforeConnecting() = runTest {
        every { JSyncApp.isAppForeground } returns false
        every { manageToken.getAccessToken() } returns null

        val useCase = ConnectTempWebSocketUseCase(manageToken, webSocketsRepo)
        val result = useCase.execute(PingMessage, "user-1")

        assertTrue(result.isFailure)
        assertEquals("Access token is null", result.exceptionOrNull()?.message)
    }
}
