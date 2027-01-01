package com.example.jsync.domain.auth.usecases

import android.content.Context
import com.example.jsync.core.helpers.BitmapHelper
import com.example.jsync.core.helpers.DeviceIdHelper
import com.example.jsync.core.helpers.FirebaseHelper
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.models.AuthTokens
import com.example.jsync.data.models.EmailVerificationException
import com.example.jsync.data.models.UnifiedSyncDataDTO
import com.example.jsync.data.models.VerificationSuccessResponse
import com.example.jsync.data.models.VerificationTokenIntent
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.JSyncDatabase
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.domain.auth.repos.AuthRepository
import com.example.jsync.domain.auth.repos.EmailVerificationRepository
import com.example.jsync.domain.sync.usecases.SyncPersonalTasksUseCase
import com.example.jsync.domain.sync.usecases.SyncRoomsUseCase
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class AuthUseCasesTest {

    private lateinit var authRepo: AuthRepository
    private lateinit var emailVerificationRepo: EmailVerificationRepository
    private lateinit var manageToken: manageToken
    private lateinit var prefDatastore: prefDatastore
    private lateinit var webSocketsRepo: WebSocketsRepo
    private lateinit var database: JSyncDatabase
    private lateinit var roomUserDao: RoomUserDao
    private lateinit var tokenAuthenticator: TokenAuthenticator
    private lateinit var syncPersonalTasksUseCase: SyncPersonalTasksUseCase
    private lateinit var syncRoomsUseCase: SyncRoomsUseCase
    private lateinit var context: Context

    @Before
    fun setUp() {
        authRepo = mockk()
        emailVerificationRepo = mockk()
        manageToken = mockk(relaxed = true)
        prefDatastore = mockk(relaxed = true)
        webSocketsRepo = mockk(relaxed = true)
        database = mockk(relaxed = true)
        roomUserDao = mockk(relaxed = true)
        tokenAuthenticator = mockk(relaxed = true)
        syncPersonalTasksUseCase = mockk(relaxed = true)
        syncRoomsUseCase = mockk(relaxed = true)
        context = mockk(relaxed = true)
        mockkObject(FirebaseHelper)
        mockkObject(RetryRequest)
        mockkObject(BitmapHelper)
        mockkObject(DeviceIdHelper)
        every { DeviceIdHelper.getDeviceId(context) } returns "device-123"
    }

    @After
    fun tearDown() {
        unmockkObject(FirebaseHelper)
        unmockkObject(RetryRequest)
        unmockkObject(BitmapHelper)
        unmockkObject(DeviceIdHelper)
    }

    @Test
    fun signIn_whenRepoSucceeds_savesTokensAndUserIdAndInvokesOnSuccess() = runTest {
        coEvery { FirebaseHelper.loadFcmTokenSync() } returns "fcm-123"
        val tokens = AuthTokens(
            accessToken = "access-abc",
            refreshToken = "refresh-xyz",
            userId = "user-1"
        )
        coEvery { authRepo.signIn("a@b.com", "secret", "fcm-123", "device-123") } returns Result.success(tokens)

        val useCase = SignInUseCase(context, authRepo, manageToken, prefDatastore, syncPersonalTasksUseCase, syncRoomsUseCase)
        var succeeded = false
        var errorMessage: String? = null

        useCase.signIn(
            email = "a@b.com",
            password = "secret",
            onSuccess = { succeeded = true },
            onError = { errorMessage = it }
        )

        assertTrue(succeeded)
        assertEquals(null, errorMessage)
        verify { manageToken.saveTokens("access-abc", "refresh-xyz") }
        coVerify { prefDatastore.saveUserId("user-1") }
        coVerify(exactly = 0) { syncPersonalTasksUseCase.applyPersonalData(any()) }
        coVerify(exactly = 0) { syncRoomsUseCase.applyRoomData(any()) }
    }

    @Test
    fun signIn_whenRepoReturnsSyncData_appliesPersonalAndRoomDataAndSavesSeq() = runTest {
        coEvery { FirebaseHelper.loadFcmTokenSync() } returns "fcm-123"
        val syncData = UnifiedSyncDataDTO(maxSeq = 42L)
        val tokens = AuthTokens(
            accessToken = "access-abc",
            refreshToken = "refresh-xyz",
            userId = "user-1",
            syncData = syncData
        )
        coEvery { authRepo.signIn("a@b.com", "secret", "fcm-123", "device-123") } returns Result.success(tokens)

        val useCase = SignInUseCase(context, authRepo, manageToken, prefDatastore, syncPersonalTasksUseCase, syncRoomsUseCase)
        var succeeded = false

        useCase.signIn(
            email = "a@b.com",
            password = "secret",
            onSuccess = { succeeded = true },
            onError = {}
        )

        assertTrue(succeeded)
        verify { manageToken.saveTokens("access-abc", "refresh-xyz") }
        coVerify { prefDatastore.saveUserId("user-1") }
        coVerify { syncPersonalTasksUseCase.applyPersonalData(syncData.personalData) }
        coVerify { syncRoomsUseCase.applyRoomData(syncData.roomData) }
        coVerify { prefDatastore.saveSeq(42L) }
    }

    @Test
    fun signIn_whenFcmTokenIsNull_fallsBackToEmptyTokenAndPassesToRepo() = runTest {
        coEvery { FirebaseHelper.loadFcmTokenSync() } returns null
        coEvery { authRepo.signIn("a@b.com", "secret", "", "device-123") } returns Result.failure(Exception("Invalid credentials"))

        val useCase = SignInUseCase(context, authRepo, manageToken, prefDatastore, syncPersonalTasksUseCase, syncRoomsUseCase)
        var errorMessage: String? = null

        useCase.signIn(
            email = "a@b.com",
            password = "secret",
            onSuccess = {},
            onError = { errorMessage = it }
        )

        coVerify { authRepo.signIn("a@b.com", "secret", "", "device-123") }
        assertEquals("Invalid credentials", errorMessage)
        verify(exactly = 0) { manageToken.saveTokens(any(), any()) }
        coVerify(exactly = 0) { syncPersonalTasksUseCase.applyPersonalData(any()) }
        coVerify(exactly = 0) { syncRoomsUseCase.applyRoomData(any()) }
    }

    @Test
    fun sendVerificationToken_whenEmailValid_callsRepoWithEmailVerificationPurpose() = runTest {
        coEvery {
            emailVerificationRepo.sendVerification(VerificationTokenIntent.EMAIL_VERIFICATION, "alice@b.com")
        } returns Result.success(VerificationSuccessResponse(success = true))

        val useCase = SendVerificationTokenAndCreateAccountUseCase(
            context, emailVerificationRepo, manageToken, prefDatastore, roomUserDao
        )
        val result = useCase.sendVerificationToken("  alice@b.com  ")

        assertTrue(result.isSuccess)
        coVerify {
            emailVerificationRepo.sendVerification(VerificationTokenIntent.EMAIL_VERIFICATION, "alice@b.com")
        }
    }

    @Test
    fun sendVerificationToken_whenEmailInvalid_failsWithoutCallingRepo() = runTest {
        val useCase = SendVerificationTokenAndCreateAccountUseCase(
            context, emailVerificationRepo, manageToken, prefDatastore, roomUserDao
        )
        val result = useCase.sendVerificationToken("invalid-email")

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { emailVerificationRepo.sendVerification(any(), any()) }
    }

    @Test
    fun verifyTokenAndCreateAccount_whenRepoSucceeds_savesTokensUserIdAndRoomUserWithoutPassword() = runTest {
        coEvery { FirebaseHelper.loadFcmTokenSync() } returns "fcm-456"
        val tokens = AuthTokens(
            accessToken = "access-new",
            refreshToken = "refresh-new",
            userId = "user-2"
        )
        coEvery {
            emailVerificationRepo.verifyTokenAndSignUp("123456", "Alice", "secret123", "fcm-456", "device-123")
        } returns Result.success(tokens)

        val useCase = SendVerificationTokenAndCreateAccountUseCase(
            context, emailVerificationRepo, manageToken, prefDatastore, roomUserDao
        )
        val result = useCase.verifyTokenAndCreateAccount(
            token = " 123456 ",
            name = " Alice ",
            email = "alice@b.com",
            password = "secret123"
        )

        assertTrue(result.isSuccess)
        verify { manageToken.saveTokens("access-new", "refresh-new") }
        coVerify { prefDatastore.saveUserId("user-2") }
        coVerify {
            roomUserDao.upsertUser(
                match {
                    it.userId == "user-2" &&
                        it.name == "Alice" &&
                        it.email == "alice@b.com" &&
                        it.password.isEmpty() &&
                        it.syncState == SYNC_STATE.SYNCED
                }
            )
        }
    }

    @Test
    fun verifyTokenAndCreateAccount_whenTokenInvalid_returnsFailureWithoutPersistingSessionOrRoomUser() = runTest {
        coEvery { FirebaseHelper.loadFcmTokenSync() } returns null
        coEvery {
            emailVerificationRepo.verifyTokenAndSignUp("000000", "Alice", "secret123", null, "device-123")
        } returns Result.failure(EmailVerificationException(400, "Invalid or expired verification token"))

        val useCase = SendVerificationTokenAndCreateAccountUseCase(
            context, emailVerificationRepo, manageToken, prefDatastore, roomUserDao
        )
        val result = useCase.verifyTokenAndCreateAccount(
            token = "000000",
            name = "Alice",
            email = "alice@b.com",
            password = "secret123"
        )

        assertTrue(result.isFailure)
        assertEquals("Invalid or expired verification token", result.exceptionOrNull()?.message)
        verify(exactly = 0) { manageToken.saveTokens(any(), any()) }
        coVerify(exactly = 0) { prefDatastore.saveUserId(any()) }
        coVerify(exactly = 0) { roomUserDao.upsertUser(any()) }
    }

    @Test
    fun logOut_disconnectsWebSocketAndClearsUserIdTokensAndDatabase() = runTest {
        coEvery { webSocketsRepo.disconnect() } just runs
        coEvery { prefDatastore.clearUserId() } just runs

        val useCase = LogOutUseCase(prefDatastore, manageToken, webSocketsRepo, database)
        useCase.execute()

        coVerify { webSocketsRepo.disconnect() }
        coVerify { prefDatastore.clearUserId() }
        verify { manageToken.clearToken() }
        verify { database.clearAllTables() }
    }

    @Test
    fun changeProfilePicture_whenRepoSucceeds_updatesRoomUserProfileAndReturnsUrl() = runTest {
        every { prefDatastore.userId } returns flowOf("user-1")
        val rawBytes = byteArrayOf(1, 2, 3)
        val scaledBytes = byteArrayOf(4, 5)
        val url = "https://res.cloudinary.com/demo/image/upload/360x360/avatar.jpg"
        every { BitmapHelper.validateAndScaleImage(rawBytes, "image/jpeg", any()) } returns Result.success(scaledBytes)
        coEvery { authRepo.changeProfilePicture(scaledBytes, "avatar.jpg", "image/jpeg") } returns Result.success(url)

        val useCase = ChangeProfilePictureUseCase(authRepo, roomUserDao, tokenAuthenticator, prefDatastore)
        val result = useCase.execute(rawBytes, "avatar.jpg", "image/jpeg")

        assertTrue(result.isSuccess)
        assertEquals(url, result.getOrNull())
        coVerify { authRepo.changeProfilePicture(scaledBytes, "avatar.jpg", "image/jpeg") }
        coVerify { roomUserDao.updateUserProfile("user-1", url) }
    }

    @Test
    fun changeProfilePicture_whenImageExceeds4Mb_failsWithoutCallingRepoOrRoom() = runTest {
        every { prefDatastore.userId } returns flowOf("user-1")
        val oversizedBytes = ByteArray(BitmapHelper.MAX_IMAGE_SIZE_BYTES + 1)
        every { BitmapHelper.validateAndScaleImage(oversizedBytes, "image/jpeg", any()) } returns
            Result.failure(IllegalArgumentException("Image size must be 4 MB or less."))

        val useCase = ChangeProfilePictureUseCase(authRepo, roomUserDao, tokenAuthenticator, prefDatastore)
        val result = useCase.execute(oversizedBytes, "big.jpg", "image/jpeg")

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { authRepo.changeProfilePicture(any(), any(), any()) }
        coVerify(exactly = 0) { roomUserDao.updateUserProfile(any(), any()) }
    }

    @Test
    fun changeProfilePicture_whenContentTypeIsNotImage_failsWithoutCallingRepoOrRoom() = runTest {
        every { prefDatastore.userId } returns flowOf("user-1")
        val bytes = byteArrayOf(1, 2, 3)

        val useCase = ChangeProfilePictureUseCase(authRepo, roomUserDao, tokenAuthenticator, prefDatastore)
        val result = useCase.execute(bytes, "doc.pdf", "application/pdf")

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { authRepo.changeProfilePicture(any(), any(), any()) }
        coVerify(exactly = 0) { roomUserDao.updateUserProfile(any(), any()) }
    }

    @Test
    fun changeProfilePicture_whenNetworkErrorOccurs_retriesAndUpdatesRoomOnSuccess() = runTest {
        every { prefDatastore.userId } returns flowOf("user-1")
        val rawBytes = byteArrayOf(1, 2, 3)
        val scaledBytes = byteArrayOf(9, 8)
        val url = "https://res.cloudinary.com/demo/image/upload/360x360/avatar.jpg"
        every { BitmapHelper.validateAndScaleImage(rawBytes, "image/png", any()) } returns Result.success(scaledBytes)
        coEvery {
            RetryRequest.callWithRetry<Result<String>>(
                authenticator = tokenAuthenticator,
                maxRetries = any(),
                initialDelay = any(),
                block = any()
            )
        } coAnswers {
            val block = arg<suspend () -> Result<String>>(3)
            block()
            block()
        }
        coEvery { authRepo.changeProfilePicture(scaledBytes, "avatar.jpg", "image/png") } returnsMany listOf(
            Result.failure(IOException("Network error")),
            Result.success(url)
        )

        val useCase = ChangeProfilePictureUseCase(authRepo, roomUserDao, tokenAuthenticator, prefDatastore)
        val result = useCase.execute(rawBytes, "avatar.jpg", "image/png")

        assertTrue(result.isSuccess)
        assertEquals(url, result.getOrNull())
        coVerify(exactly = 2) { authRepo.changeProfilePicture(scaledBytes, "avatar.jpg", "image/png") }
        coVerify { roomUserDao.updateUserProfile("user-1", url) }
    }

    @Test
    fun changeName_whenRepoReturnsTrue_updatesRoomUserName() = runTest {
        every { prefDatastore.userId } returns flowOf("user-1")
        coEvery { authRepo.changeName("New Name") } returns Result.success(true)

        val useCase = ChangeNameUseCase(authRepo, roomUserDao, tokenAuthenticator, prefDatastore)
        val result = useCase.execute("  New Name  ")

        assertTrue(result.isSuccess)
        assertEquals(true, result.getOrNull())
        coVerify { roomUserDao.updateUserName("user-1", "New Name") }
    }

    @Test
    fun changeName_whenBlank_failsWithoutCallingRepoOrRoom() = runTest {
        every { prefDatastore.userId } returns flowOf("user-1")

        val useCase = ChangeNameUseCase(authRepo, roomUserDao, tokenAuthenticator, prefDatastore)
        val result = useCase.execute("   ")

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { authRepo.changeName(any()) }
        coVerify(exactly = 0) { roomUserDao.updateUserName(any(), any()) }
    }

    @Test
    fun changeName_whenServerReturnsFalse_failsWithoutUpdatingRoom() = runTest {
        every { prefDatastore.userId } returns flowOf("user-1")
        coEvery { authRepo.changeName("New Name") } returns Result.success(false)

        val useCase = ChangeNameUseCase(authRepo, roomUserDao, tokenAuthenticator, prefDatastore)
        val result = useCase.execute("New Name")

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { roomUserDao.updateUserName(any(), any()) }
    }

    @Test
    fun getVerificationToken_whenEmailValid_callsRepoWithPurpose() = runTest {
        coEvery {
            emailVerificationRepo.sendVerification(VerificationTokenIntent.ACCOUNT_PASSWORD_RESET, "alice@b.com")
        } returns Result.success(VerificationSuccessResponse(success = true))

        val useCase = GetVerificationTokenUseCase(emailVerificationRepo)
        val result = useCase.execute("  alice@b.com  ", VerificationTokenIntent.ACCOUNT_PASSWORD_RESET)

        assertTrue(result.isSuccess)
        coVerify {
            emailVerificationRepo.sendVerification(VerificationTokenIntent.ACCOUNT_PASSWORD_RESET, "alice@b.com")
        }
    }

    @Test
    fun getVerificationToken_whenEmailInvalid_failsWithoutCallingRepo() = runTest {
        val useCase = GetVerificationTokenUseCase(emailVerificationRepo)
        val result = useCase.execute("bad-email", VerificationTokenIntent.EMAIL_VERIFICATION)

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { emailVerificationRepo.sendVerification(any(), any()) }
    }

    @Test
    fun verifyTokenAndChangePassword_whenValid_callsRepoWithTrimmedToken() = runTest {
        coEvery {
            emailVerificationRepo.verifyTokenAndResetPassword("123456", "newSecret1")
        } returns Result.success(VerificationSuccessResponse(success = true))

        val useCase = VerifyTokenAndChangePasswordUseCase(emailVerificationRepo)
        val result = useCase.execute(" 123456 ", "newSecret1")

        assertTrue(result.isSuccess)
        coVerify {
            emailVerificationRepo.verifyTokenAndResetPassword("123456", "newSecret1")
        }
    }

    @Test
    fun verifyTokenAndChangePassword_whenTokenBlankOrPasswordShort_failsWithoutCallingRepo() = runTest {
        val useCase = VerifyTokenAndChangePasswordUseCase(emailVerificationRepo)

        val blankTokenResult = useCase.execute("   ", "newSecret1")
        val shortPassResult = useCase.execute("123456", "123")

        assertTrue(blankTokenResult.isFailure)
        assertTrue(shortPassResult.isFailure)
        coVerify(exactly = 0) { emailVerificationRepo.verifyTokenAndResetPassword(any(), any()) }
    }
}
