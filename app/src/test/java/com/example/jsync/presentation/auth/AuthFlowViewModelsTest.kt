package com.example.jsync.presentation.auth

import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.TemporaryAuthState
import com.example.jsync.data.models.AuthTokens
import com.example.jsync.data.models.EmailVerificationException
import com.example.jsync.data.models.VerificationSuccessResponse
import com.example.jsync.data.models.VerificationTokenIntent
import com.example.jsync.domain.auth.usecases.GetVerificationTokenUseCase
import com.example.jsync.domain.auth.usecases.SendVerificationTokenAndCreateAccountUseCase
import com.example.jsync.domain.auth.usecases.SignInUseCase
import com.example.jsync.domain.auth.usecases.VerifyTokenAndChangePasswordUseCase
import com.example.jsync.presentation.auth.getEmailForPasswordReset.GetEmailForPasswordResetViewModel
import com.example.jsync.presentation.auth.mainAuth.AuthScreenViewModel
import com.example.jsync.presentation.auth.verify.VerifyTokenViewModel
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
class AuthFlowViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var getVerificationTokenUseCase: GetVerificationTokenUseCase
    private lateinit var sendVerificationTokenAndCreateAccountUseCase: SendVerificationTokenAndCreateAccountUseCase
    private lateinit var verifyTokenAndChangePasswordUseCase: VerifyTokenAndChangePasswordUseCase
    private lateinit var signInUseCase: SignInUseCase
    private lateinit var networkObserver: NetworkObserver
    private lateinit var temporaryAuthState: TemporaryAuthState

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        getVerificationTokenUseCase = mockk()
        sendVerificationTokenAndCreateAccountUseCase = mockk()
        verifyTokenAndChangePasswordUseCase = mockk()
        signInUseCase = mockk(relaxed = true)
        networkObserver = mockk {
            every { observeNetwork() } returns flowOf(true)
        }
        temporaryAuthState = TemporaryAuthState()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun authViewModel_signUp_storesTempStateAndInvokesOnSuccessOnlyWhenTokenSent() = runTest {
        coEvery {
            getVerificationTokenUseCase.execute("alice@b.com", VerificationTokenIntent.EMAIL_VERIFICATION)
        } returns Result.success(VerificationSuccessResponse(success = true))

        val viewModel = AuthScreenViewModel(
            getVerificationTokenUseCase = getVerificationTokenUseCase,
            signInUseCase = signInUseCase,
            networkObserver = networkObserver,
            temporaryAuthState = temporaryAuthState,
        )

        var succeeded = false
        var errorMessage: String? = null
        viewModel.signUp(
            name = " Alice ",
            email = " alice@b.com ",
            password = "secret123",
            onSuccess = { succeeded = true },
            onError = { errorMessage = it },
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        assertNull(errorMessage)
        assertEquals("Alice", temporaryAuthState.getName())
        assertEquals("alice@b.com", temporaryAuthState.getEmail())
        assertEquals("secret123", temporaryAuthState.getPassword())
        coVerify {
            getVerificationTokenUseCase.execute("alice@b.com", VerificationTokenIntent.EMAIL_VERIFICATION)
        }
    }

    @Test
    fun authViewModel_signUp_whenTokenRequestFails_clearsTempStateAndDoesNotNavigate() = runTest {
        coEvery {
            getVerificationTokenUseCase.execute("alice@b.com", VerificationTokenIntent.EMAIL_VERIFICATION)
        } returns Result.failure(EmailVerificationException(500, "Failed to send email"))

        val viewModel = AuthScreenViewModel(
            getVerificationTokenUseCase = getVerificationTokenUseCase,
            signInUseCase = signInUseCase,
            networkObserver = networkObserver,
            temporaryAuthState = temporaryAuthState,
        )

        var succeeded = false
        var errorMessage: String? = null
        viewModel.signUp(
            name = "Alice",
            email = "alice@b.com",
            password = "secret123",
            onSuccess = { succeeded = true },
            onError = { errorMessage = it },
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Failed to send email", errorMessage)
        assertNull(temporaryAuthState.getName())
        assertNull(temporaryAuthState.getEmail())
        assertNull(temporaryAuthState.getPassword())
    }

    @Test
    fun verifyTokenViewModel_emailVerification_callsSignUpUseCaseAndClearsStateOnSuccess() = runTest {
        temporaryAuthState.setAuthData(name = "Alice", email = "alice@b.com", password = "secret123")
        coEvery {
            sendVerificationTokenAndCreateAccountUseCase.verifyTokenAndCreateAccount(
                token = "123456",
                name = "Alice",
                email = "alice@b.com",
                password = "secret123",
            )
        } returns Result.success(AuthTokens("access", "refresh", "user-1"))

        val viewModel = VerifyTokenViewModel(
            sendVerificationTokenAndCreateAccountUseCase = sendVerificationTokenAndCreateAccountUseCase,
            verifyTokenAndChangePasswordUseCase = verifyTokenAndChangePasswordUseCase,
            temporaryAuthState = temporaryAuthState,
        )

        viewModel.onTokenChanged("123456")
        var succeeded = false
        viewModel.submit(VerificationTokenIntent.EMAIL_VERIFICATION) {
            succeeded = true
        }
        advanceUntilIdle()

        assertTrue(succeeded)
        assertNull(temporaryAuthState.getName())
        assertNull(temporaryAuthState.getEmail())
        assertNull(temporaryAuthState.getPassword())
        assertEquals("", viewModel.uiState.value.token)
        assertNull(viewModel.uiState.value.submitError)
    }

    @Test
    fun verifyTokenViewModel_emailVerification_whenTokenInvalid_keepsTempStateForRetry() = runTest {
        temporaryAuthState.setAuthData(name = "Alice", email = "alice@b.com", password = "secret123")
        coEvery {
            sendVerificationTokenAndCreateAccountUseCase.verifyTokenAndCreateAccount(
                token = "000000",
                name = "Alice",
                email = "alice@b.com",
                password = "secret123",
            )
        } returns Result.failure(EmailVerificationException(400, "Invalid or expired verification token"))

        val viewModel = VerifyTokenViewModel(
            sendVerificationTokenAndCreateAccountUseCase = sendVerificationTokenAndCreateAccountUseCase,
            verifyTokenAndChangePasswordUseCase = verifyTokenAndChangePasswordUseCase,
            temporaryAuthState = temporaryAuthState,
        )

        viewModel.onTokenChanged("000000")
        var succeeded = false
        viewModel.submit(VerificationTokenIntent.EMAIL_VERIFICATION) {
            succeeded = true
        }
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Invalid or expired verification token", viewModel.uiState.value.submitError)
        assertEquals("Alice", temporaryAuthState.getName())
        assertEquals("alice@b.com", temporaryAuthState.getEmail())
        assertEquals("secret123", temporaryAuthState.getPassword())
    }

    @Test
    fun getEmailForPasswordResetViewModel_whenUseCaseSucceeds_invokesOnTokenSent() = runTest {
        coEvery {
            getVerificationTokenUseCase.execute("alice@b.com", VerificationTokenIntent.ACCOUNT_PASSWORD_RESET)
        } returns Result.success(VerificationSuccessResponse(success = true))

        val viewModel = GetEmailForPasswordResetViewModel(getVerificationTokenUseCase)
        viewModel.onEmailChanged(" alice@b.com ")
        var sentEmail: String? = null
        viewModel.sendVerificationToken { sentEmail = it }
        advanceUntilIdle()

        assertEquals("alice@b.com", sentEmail)
        assertNull(viewModel.uiState.value.submitError)
        assertFalse(viewModel.uiState.value.isSending)
    }

    @Test
    fun getEmailForPasswordResetViewModel_whenUseCaseFails_setsSubmitErrorWithoutNavigating() = runTest {
        coEvery {
            getVerificationTokenUseCase.execute("alice@b.com", VerificationTokenIntent.ACCOUNT_PASSWORD_RESET)
        } returns Result.failure(EmailVerificationException(500, "Email delivery failed"))

        val viewModel = GetEmailForPasswordResetViewModel(getVerificationTokenUseCase)
        viewModel.onEmailChanged("alice@b.com")
        var sentEmail: String? = null
        viewModel.sendVerificationToken { sentEmail = it }
        advanceUntilIdle()

        assertNull(sentEmail)
        assertEquals("Email delivery failed", viewModel.uiState.value.submitError)
        assertFalse(viewModel.uiState.value.isSending)
    }

    @Test
    fun verifyTokenViewModel_passwordReset_callsChangePasswordUseCaseAndClearsSensitiveStateOnSuccess() = runTest {
        coEvery {
            verifyTokenAndChangePasswordUseCase.execute("654321", "newPass1")
        } returns Result.success(VerificationSuccessResponse(success = true))

        val viewModel = VerifyTokenViewModel(
            sendVerificationTokenAndCreateAccountUseCase = sendVerificationTokenAndCreateAccountUseCase,
            verifyTokenAndChangePasswordUseCase = verifyTokenAndChangePasswordUseCase,
            temporaryAuthState = temporaryAuthState,
        )

        viewModel.onTokenChanged("654321")
        viewModel.onPasswordChanged("newPass1")
        viewModel.onConfirmPasswordChanged("newPass1")
        var succeeded = false
        viewModel.submit(VerificationTokenIntent.ACCOUNT_PASSWORD_RESET) {
            succeeded = true
        }
        advanceUntilIdle()

        assertTrue(succeeded)
        assertEquals("", viewModel.uiState.value.token)
        assertEquals("", viewModel.uiState.value.password)
        assertEquals("", viewModel.uiState.value.confirmPassword)
        assertNull(viewModel.uiState.value.submitError)
    }

    @Test
    fun verifyTokenViewModel_passwordReset_whenUseCaseFails_setsSubmitErrorAndDoesNotSucceed() = runTest {
        coEvery {
            verifyTokenAndChangePasswordUseCase.execute("654321", "newPass1")
        } returns Result.failure(EmailVerificationException(400, "Invalid or expired verification token"))

        val viewModel = VerifyTokenViewModel(
            sendVerificationTokenAndCreateAccountUseCase = sendVerificationTokenAndCreateAccountUseCase,
            verifyTokenAndChangePasswordUseCase = verifyTokenAndChangePasswordUseCase,
            temporaryAuthState = temporaryAuthState,
        )

        viewModel.onTokenChanged("654321")
        viewModel.onPasswordChanged("newPass1")
        viewModel.onConfirmPasswordChanged("newPass1")
        var succeeded = false
        viewModel.submit(VerificationTokenIntent.ACCOUNT_PASSWORD_RESET) {
            succeeded = true
        }
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Invalid or expired verification token", viewModel.uiState.value.submitError)
    }
}
