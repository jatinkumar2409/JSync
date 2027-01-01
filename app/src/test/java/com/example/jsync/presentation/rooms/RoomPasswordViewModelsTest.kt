package com.example.jsync.presentation.rooms

import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.models.VerificationSuccessResponse
import com.example.jsync.data.models.VerificationTokenIntent
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.entities.RoomUser
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.domain.auth.usecases.GetVerificationTokenUseCase
import com.example.jsync.domain.rooms.usecases.ChangeRoomPasswordUseCase
import com.example.jsync.domain.rooms.usecases.VerifyAndResetRoomPasswordUseCase
import com.example.jsync.presentation.rooms.changePassword.ChangeRoomPasswordViewModel
import com.example.jsync.presentation.rooms.resetPassword.ResetRoomPasswordViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomPasswordViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var changeRoomPasswordUseCase: ChangeRoomPasswordUseCase
    private lateinit var verifyAndResetRoomPasswordUseCase: VerifyAndResetRoomPasswordUseCase
    private lateinit var getVerificationTokenUseCase: GetVerificationTokenUseCase
    private lateinit var roomUserDao: RoomUserDao
    private lateinit var taskRoomDao: TaskRoomDao
    private lateinit var prefDatastore: prefDatastore

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        changeRoomPasswordUseCase = mockk()
        verifyAndResetRoomPasswordUseCase = mockk()
        getVerificationTokenUseCase = mockk()
        roomUserDao = mockk()
        taskRoomDao = mockk(relaxed = true)
        prefDatastore = mockk()
        every { prefDatastore.userId } returns flowOf("u1")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun changeRoomPassword_whenValidAndSucceeds_updatesLocalRoomAndInvokesOnSuccess() = runTest(testDispatcher) {
        val existingRoom = TaskRoom(id = "r1", creatorId = "u1", title = "Room", password = "old")
        coEvery { changeRoomPasswordUseCase.execute("r1", "old", "newPass1") } returns Result.success(true)
        coEvery { taskRoomDao.getTaskRoomById("r1") } returns existingRoom

        val viewModel = ChangeRoomPasswordViewModel(
            changeRoomPasswordUseCase, getVerificationTokenUseCase, roomUserDao, taskRoomDao, prefDatastore
        )
        viewModel.onOldPasswordChanged("old")
        viewModel.onNewPasswordChanged("newPass1")
        viewModel.onConfirmNewPasswordChanged("newPass1")

        var succeeded = false
        viewModel.changePassword("r1") { succeeded = true }
        advanceUntilIdle()

        assertTrue(succeeded)
        coVerify { taskRoomDao.upsertTaskRoom(match { it.id == "r1" && it.password == "newPass1" }) }
        assertEquals("", viewModel.uiState.value.oldPassword)
        assertNull(viewModel.uiState.value.submitError)
    }

    @Test
    fun changeRoomPassword_whenConfirmMismatch_setsErrorWithoutCallingUseCase() = runTest(testDispatcher) {
        val viewModel = ChangeRoomPasswordViewModel(
            changeRoomPasswordUseCase, getVerificationTokenUseCase, roomUserDao, taskRoomDao, prefDatastore
        )
        viewModel.onOldPasswordChanged("old")
        viewModel.onNewPasswordChanged("newPass1")
        viewModel.onConfirmNewPasswordChanged("different")

        var succeeded = false
        viewModel.changePassword("r1") { succeeded = true }
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Passwords do not match", viewModel.uiState.value.confirmPasswordError)
        coVerify(exactly = 0) { changeRoomPasswordUseCase.execute(any(), any(), any()) }
    }

    @Test
    fun sendForgotPasswordVerification_callsUseCaseWithRoomPasswordResetIntentAndNavigatesOnSuccess() = runTest(testDispatcher) {
        coEvery { roomUserDao.getUserById("u1") } returns RoomUser(
            userId = "u1",
            name = "Alice",
            email = "alice@example.com"
        )
        coEvery {
            getVerificationTokenUseCase.execute("alice@example.com", VerificationTokenIntent.ROOM_PASSWORD_RESET)
        } returns Result.success(VerificationSuccessResponse(success = true))

        val viewModel = ChangeRoomPasswordViewModel(
            changeRoomPasswordUseCase, getVerificationTokenUseCase, roomUserDao, taskRoomDao, prefDatastore
        )
        var navigated = false
        viewModel.sendForgotPasswordVerification { navigated = true }
        advanceUntilIdle()

        assertTrue(navigated)
        coVerify {
            getVerificationTokenUseCase.execute("alice@example.com", VerificationTokenIntent.ROOM_PASSWORD_RESET)
        }
    }

    @Test
    fun resetRoomPassword_whenSucceeds_updatesLocalRoomAndInvokesOnSuccess() = runTest(testDispatcher) {
        val existingRoom = TaskRoom(id = "r1", creatorId = "u1", title = "Room", password = "old")
        coEvery { verifyAndResetRoomPasswordUseCase.execute("r1", "123456", "resetPass") } returns Result.success(true)
        coEvery { taskRoomDao.getTaskRoomById("r1") } returns existingRoom

        val viewModel = ResetRoomPasswordViewModel(verifyAndResetRoomPasswordUseCase, taskRoomDao)
        viewModel.onTokenChanged(" 123456 ")
        viewModel.onNewPasswordChanged("resetPass")
        viewModel.onConfirmNewPasswordChanged("resetPass")

        var resetDone = false
        viewModel.verifyAndChangePassword("r1") { resetDone = true }
        advanceUntilIdle()

        assertTrue(resetDone)
        coVerify { taskRoomDao.upsertTaskRoom(match { it.id == "r1" && it.password == "resetPass" }) }
        assertEquals("", viewModel.uiState.value.token)
        assertNull(viewModel.uiState.value.submitError)
    }

    @Test
    fun resetRoomPassword_whenFails_showsSubmitErrorAndKeepsInput() = runTest(testDispatcher) {
        coEvery {
            verifyAndResetRoomPasswordUseCase.execute("r1", "000000", "resetPass")
        } returns Result.failure(Exception("Invalid or expired token"))

        val viewModel = ResetRoomPasswordViewModel(verifyAndResetRoomPasswordUseCase, taskRoomDao)
        viewModel.onTokenChanged("000000")
        viewModel.onNewPasswordChanged("resetPass")
        viewModel.onConfirmNewPasswordChanged("resetPass")

        var resetDone = false
        viewModel.verifyAndChangePassword("r1") { resetDone = true }
        advanceUntilIdle()

        assertFalse(resetDone)
        assertEquals("Invalid or expired token", viewModel.uiState.value.submitError)
        assertEquals("000000", viewModel.uiState.value.token)
    }
}
