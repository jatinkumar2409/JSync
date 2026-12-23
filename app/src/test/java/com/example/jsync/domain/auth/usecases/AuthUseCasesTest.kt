package com.example.jsync.domain.auth.usecases

import com.example.jsync.core.helpers.FirebaseHelper
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.models.AuthTokens
import com.example.jsync.data.room.JSyncDatabase
import com.example.jsync.domain.auth.repos.AuthRepository
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthUseCasesTest {

    private lateinit var authRepo: AuthRepository
    private lateinit var manageToken: manageToken
    private lateinit var prefDatastore: prefDatastore
    private lateinit var webSocketsRepo: WebSocketsRepo
    private lateinit var database: JSyncDatabase

    @Before
    fun setUp() {
        authRepo = mockk()
        manageToken = mockk(relaxed = true)
        prefDatastore = mockk(relaxed = true)
        webSocketsRepo = mockk(relaxed = true)
        database = mockk(relaxed = true)
        mockkObject(FirebaseHelper)
    }

    @After
    fun tearDown() {
        unmockkObject(FirebaseHelper)
    }

    @Test
    fun signIn_whenRepoSucceeds_savesTokensAndUserIdAndInvokesOnSuccess() = runTest {
        coEvery { FirebaseHelper.loadFcmTokenSync() } returns "fcm-123"
        val tokens = AuthTokens(
            accessToken = "access-abc",
            refreshToken = "refresh-xyz",
            userId = "user-1"
        )
        coEvery { authRepo.signIn("a@b.com", "secret", "fcm-123") } returns Result.success(tokens)

        val useCase = SignInUseCase(authRepo, manageToken, prefDatastore)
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
    }

    @Test
    fun signIn_whenFcmTokenIsNull_fallsBackToEmptyTokenAndPassesToRepo() = runTest {
        coEvery { FirebaseHelper.loadFcmTokenSync() } returns null
        coEvery { authRepo.signIn("a@b.com", "secret", "") } returns Result.failure(Exception("Invalid credentials"))

        val useCase = SignInUseCase(authRepo, manageToken, prefDatastore)
        var errorMessage: String? = null

        useCase.signIn(
            email = "a@b.com",
            password = "secret",
            onSuccess = {},
            onError = { errorMessage = it }
        )

        coVerify { authRepo.signIn("a@b.com", "secret", "") }
        assertEquals("Invalid credentials", errorMessage)
        verify(exactly = 0) { manageToken.saveTokens(any(), any()) }
    }

    @Test
    fun signUp_whenRepoSucceeds_savesTokensAndUserIdAndInvokesOnSuccess() = runTest {
        coEvery { FirebaseHelper.loadFcmTokenSync() } returns "fcm-456"
        val tokens = AuthTokens(
            accessToken = "access-new",
            refreshToken = "refresh-new",
            userId = "user-2"
        )
        coEvery { authRepo.signUp("Alice", "alice@b.com", "pass", "fcm-456") } returns Result.success(tokens)

        val useCase = SignUpUseCase(authRepo, manageToken, prefDatastore)
        var succeeded = false

        useCase.signUp(
            name = "Alice",
            email = "alice@b.com",
            password = "pass",
            onSuccess = { succeeded = true },
            onError = {}
        )

        assertTrue(succeeded)
        verify { manageToken.saveTokens("access-new", "refresh-new") }
        coVerify { prefDatastore.saveUserId("user-2") }
    }

    @Test
    fun signUp_whenExceptionThrown_invokesOnErrorWithMessage() = runTest {
        coEvery { FirebaseHelper.loadFcmTokenSync() } throws RuntimeException("Firebase unavailable")

        val useCase = SignUpUseCase(authRepo, manageToken, prefDatastore)
        var errorMessage: String? = null

        useCase.signUp(
            name = "Alice",
            email = "alice@b.com",
            password = "pass",
            onSuccess = {},
            onError = { errorMessage = it }
        )

        assertEquals("Firebase unavailable", errorMessage)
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
}
