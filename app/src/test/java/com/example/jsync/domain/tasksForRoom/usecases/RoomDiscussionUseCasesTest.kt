package com.example.jsync.domain.tasksForRoom.usecases

import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage
import com.example.jsync.domain.tasksForRoom.repos.TaskForRoomDiscussionMessageRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class RoomDiscussionUseCasesTest {

    private lateinit var repo: TaskForRoomDiscussionMessageRepository
    private lateinit var dao: TaskForRoomDiscussionMessageDao
    private lateinit var tokenAuthenticator: TokenAuthenticator
    private lateinit var syncSchedular: SyncSchedular

    @Before
    fun setUp() {
        repo = mockk()
        dao = mockk(relaxed = true)
        tokenAuthenticator = mockk(relaxed = true)
        syncSchedular = mockk(relaxed = true)
    }

    private fun sampleMessage(
        id: String = "m1",
        version: Long = 1L,
        syncState: SYNC_STATE = SYNC_STATE.SYNCED,
        hasRead: Boolean = false
    ) = TaskForRoomDiscussionMessage(
        id = id,
        taskForRoomId = "rt1",
        memberId = "u1",
        message = "Hello team",
        createdAt = 1000L,
        updatedAt = 1000L,
        isDeleted = false,
        version = version,
        syncState = syncState,
        hasRead = hasRead
    )

    @Test
    fun addDiscussionMessage_setsHasReadTrueSavesEnqueuesSyncAndMarksSyncedOnSuccess() = runTest {
        coEvery { repo.addTaskForRoomDiscussionMessage(any()) } returns Result.success(true)
        val msg = sampleMessage(version = 0L, syncState = SYNC_STATE.UNSYNCED, hasRead = false)

        val useCase = AddTaskForRoomDiscussionMessageUseCase(repo, dao, tokenAuthenticator, syncSchedular)
        useCase.execute(msg)

        coVerify { dao.upsertMessage(match { it.id == "m1" && it.version == 1L && it.hasRead && it.syncState == SYNC_STATE.TO_BE_CREATED }) }
        verify { syncSchedular.enqueueSyncForRooms() }
        coVerify { dao.markSyncedIfUnchanged("m1", 1L) }
    }

    @Test
    fun updateDiscussionMessage_whenSynced_incrementsVersionSetsHasReadTrueAndCallsUpdateEndpoint() = runTest {
        val synced = sampleMessage(version = 2L, syncState = SYNC_STATE.SYNCED)
        coEvery { dao.getMessageById("m1") } returns synced
        coEvery { repo.updateTaskForRoomDiscussionMessage(any()) } returns Result.success(true)

        val useCase = UpdateTaskForRoomDiscussionMessageUseCase(repo, dao, tokenAuthenticator, syncSchedular)
        useCase.execute(synced.copy(message = "Updated text"))

        coVerify { dao.upsertMessage(match { it.version == 3L && it.hasRead && it.syncState == SYNC_STATE.TO_BE_UPDATED }) }
        coVerify { repo.updateTaskForRoomDiscussionMessage(match { it.id == "m1" && it.version == 3L }) }
        coVerify { dao.markSyncedIfUnchanged("m1", 3L) }
    }

    @Test
    fun updateDiscussionMessage_whenStillToBeCreated_preservesVersionAndStateAndCallsAddEndpoint() = runTest {
        val pendingCreate = sampleMessage(version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { dao.getMessageById("m1") } returns pendingCreate
        coEvery { repo.addTaskForRoomDiscussionMessage(any()) } returns Result.success(true)

        val useCase = UpdateTaskForRoomDiscussionMessageUseCase(repo, dao, tokenAuthenticator, syncSchedular)
        useCase.execute(pendingCreate.copy(message = "Edited offline"))

        coVerify { dao.upsertMessage(match { it.version == 1L && it.hasRead && it.syncState == SYNC_STATE.TO_BE_CREATED }) }
        coVerify { repo.addTaskForRoomDiscussionMessage(match { it.id == "m1" && it.version == 1L }) }
        coVerify { dao.markSyncedIfUnchanged("m1", 1L) }
    }

    @Test
    fun deleteDiscussionMessage_handlesToBeCreatedSyncedAndAlreadyUnsyncedStates() = runTest {
        val useCase = DeleteTaskForRoomDiscussionMessageUseCase(repo, dao, tokenAuthenticator, syncSchedular)

        val localOnly = sampleMessage("m1", syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { dao.getMessageById("m1") } returns localOnly
        useCase.execute(localOnly)
        coVerify { dao.deleteMessage(localOnly) }

        val synced = sampleMessage("m2", version = 2L, syncState = SYNC_STATE.SYNCED)
        coEvery { dao.getMessageById("m2") } returns synced
        coEvery { repo.deleteTaskForRoomDiscussionMessage("m2", 3L) } returns Result.success(true)
        useCase.execute(synced)
        coVerify { dao.upsertMessage(match { it.id == "m2" && it.version == 3L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
        coVerify { dao.deleteMessage(match { it.id == "m2" && it.version == 3L }) }

        val pendingUpdate = sampleMessage("m3", version = 4L, syncState = SYNC_STATE.TO_BE_UPDATED)
        coEvery { dao.getMessageById("m3") } returns pendingUpdate
        coEvery { repo.deleteTaskForRoomDiscussionMessage("m3", 4L) } returns Result.failure(Exception("404"))
        useCase.execute(pendingUpdate)
        coVerify { dao.upsertMessage(match { it.id == "m3" && it.version == 4L && it.syncState == SYNC_STATE.TO_BE_DELETED }) }
    }

    @Test
    fun retryDiscussionMessage_handlesCreateUpdateDeleteAndStaleConflict() = runTest {
        val useCase = RetryTaskDiscussionMessageForRoomUseCase(repo, dao, tokenAuthenticator)

        val toCreate = sampleMessage("m1", version = 1L, syncState = SYNC_STATE.TO_BE_CREATED)
        coEvery { repo.addTaskForRoomDiscussionMessage(any()) } returns Result.success(true)
        useCase.execute(toCreate)
        coVerify { dao.markSyncedIfUnchanged("m1", 1L) }

        val toUpdate = sampleMessage("m2", version = 2L, syncState = SYNC_STATE.TO_BE_UPDATED)
        coEvery { repo.updateTaskForRoomDiscussionMessage(any()) } returns Result.success(true)
        useCase.execute(toUpdate)
        coVerify { dao.markSyncedIfUnchanged("m2", 2L) }

        val toDelete = sampleMessage("m3", version = 3L, syncState = SYNC_STATE.TO_BE_DELETED)
        coEvery { repo.deleteTaskForRoomDiscussionMessage("m3", 3L) } returns Result.success(true)
        useCase.execute(toDelete)
        coVerify { dao.deleteMessage(toDelete) }

        val stale = sampleMessage("m4", version = 1L, syncState = SYNC_STATE.TO_BE_UPDATED)
        val staleJson = """{"detail":{"error":"stale","message":"Stale","data":{"id":"m4","taskForRoomId":"rt1","memberId":"u1","message":"Server","createdAt":1000,"updatedAt":2000,"isDeleted":false,"version":5}}}"""
        coEvery { repo.updateTaskForRoomDiscussionMessage(any()) } returns Result.failure(Exception(staleJson))
        useCase.execute(stale)
        coVerify { dao.upsertMessage(match { it.id == "m4" && it.message == "Server" && it.version == 5L && it.syncState == SYNC_STATE.SYNCED }) }
    }
}
