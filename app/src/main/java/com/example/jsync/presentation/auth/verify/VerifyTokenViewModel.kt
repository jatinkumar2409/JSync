package com.example.jsync.presentation.auth.verify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.TemporaryAuthState
import com.example.jsync.data.models.VerificationTokenIntent
import com.example.jsync.domain.auth.usecases.SendVerificationTokenAndCreateAccountUseCase
import com.example.jsync.domain.auth.usecases.VerifyTokenAndChangePasswordUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VerifyTokenUiState(
    val token: String = "",
    val tokenError: String? = null,
    val password: String = "",
    val confirmPassword: String = "",
    val isPasswordVisible: Boolean = false,
    val isConfirmPasswordVisible: Boolean = false,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val submitError: String? = null,
    val isSubmitting: Boolean = false,
) {
    val isTokenComplete: Boolean
        get() = token.length == TOKEN_LENGTH

    fun canSubmit(purpose: VerificationTokenIntent): Boolean = when (purpose) {
        VerificationTokenIntent.EMAIL_VERIFICATION -> isTokenComplete && !isSubmitting
        VerificationTokenIntent.ACCOUNT_PASSWORD_RESET,
        VerificationTokenIntent.ROOM_PASSWORD_RESET ->
            isTokenComplete && password.isNotBlank() && confirmPassword.isNotBlank() && !isSubmitting
    }

    companion object {
        const val TOKEN_LENGTH = 6
    }
}

class VerifyTokenViewModel(
    private val sendVerificationTokenAndCreateAccountUseCase: SendVerificationTokenAndCreateAccountUseCase,
    private val verifyTokenAndChangePasswordUseCase: VerifyTokenAndChangePasswordUseCase,
    private val temporaryAuthState: TemporaryAuthState,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VerifyTokenUiState())
    val uiState: StateFlow<VerifyTokenUiState> = _uiState.asStateFlow()
    fun onTokenChanged(input: String) {
        _uiState.update { state ->
            state.copy(
                token = input,
                tokenError = null,
                submitError = null,
            )
        }
    }

    fun onPasswordChanged(newPassword: String) {
        _uiState.update { state ->
            state.copy(
                password = newPassword,
                passwordError = null,
                submitError = null,
                confirmPasswordError = if (state.confirmPasswordError != null && state.confirmPassword == newPassword) {
                    null
                } else {
                    state.confirmPasswordError
                },
            )
        }
    }

    fun onConfirmPasswordChanged(newConfirmPassword: String) {
        _uiState.update { state ->
            state.copy(
                confirmPassword = newConfirmPassword,
                confirmPasswordError = null,
                submitError = null,
            )
        }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun toggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(isConfirmPasswordVisible = !it.isConfirmPasswordVisible) }
    }

    fun clearTemporaryAuthData(purpose: VerificationTokenIntent) {
        if (purpose == VerificationTokenIntent.EMAIL_VERIFICATION) {
            temporaryAuthState.clear()
        }
    }

    fun submit(
        purpose: VerificationTokenIntent,
        onSuccess: () -> Unit = {},
    ) {
        if (_uiState.value.isSubmitting) return

        val state = _uiState.value
        val tokenErr = if (state.token.length != VerifyTokenUiState.TOKEN_LENGTH) {
            "Please enter the 6-digit verification token"
        } else {
            null
        }

        var passwordErr: String? = null
        var confirmErr: String? = null
        if (purpose == VerificationTokenIntent.ACCOUNT_PASSWORD_RESET) {
            passwordErr = when {
                state.password.isBlank() -> "Password cannot be empty"
                state.password.length < MIN_PASSWORD_LENGTH -> "Password must be at least $MIN_PASSWORD_LENGTH characters"
                else -> null
            }
            confirmErr = when {
                state.confirmPassword.isBlank() -> "Please confirm your password"
                state.confirmPassword != state.password -> "Passwords do not match"
                else -> null
            }
        }

        if (tokenErr != null || passwordErr != null || confirmErr != null) {
            _uiState.update {
                it.copy(
                    tokenError = tokenErr,
                    passwordError = passwordErr,
                    confirmPasswordError = confirmErr,
                )
            }
            return
        }

        when (purpose) {
            VerificationTokenIntent.EMAIL_VERIFICATION -> {
                val name = temporaryAuthState.getName()
                val email = temporaryAuthState.getEmail()
                val password = temporaryAuthState.getPassword()

                if (name.isNullOrBlank() || email.isNullOrBlank() || password.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            submitError = "Sign-up details expired. Please go back and try signing up again.",
                        )
                    }
                    return
                }

                _uiState.update {
                    it.copy(
                        isSubmitting = true,
                        tokenError = null,
                        submitError = null,
                    )
                }

                viewModelScope.launch {
                    val result = sendVerificationTokenAndCreateAccountUseCase.verifyTokenAndCreateAccount(
                        token = state.token,
                        name = name,
                        email = email,
                        password = password,
                    )
                    result.fold(
                        onSuccess = {
                            temporaryAuthState.clear()
                            _uiState.update {
                                it.copy(
                                    token = "",
                                    password = "",
                                    confirmPassword = "",
                                    isSubmitting = false,
                                    submitError = null,
                                )
                            }
                            onSuccess()
                        },
                        onFailure = { error ->
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    submitError = error.message ?: "Verification failed. Please check the token and try again.",
                                )
                            }
                        },
                    )
                }
            }

            VerificationTokenIntent.ACCOUNT_PASSWORD_RESET -> {
                _uiState.update {
                    it.copy(
                        isSubmitting = true,
                        tokenError = null,
                        passwordError = null,
                        confirmPasswordError = null,
                        submitError = null,
                    )
                }

                viewModelScope.launch {
                    val result = verifyTokenAndChangePasswordUseCase.execute(
                        token = state.token,
                        newPassword = state.password,
                    )
                    result.fold(
                        onSuccess = { response ->
                            if (response.success) {
                                _uiState.update {
                                    it.copy(
                                        token = "",
                                        password = "",
                                        confirmPassword = "",
                                        isSubmitting = false,
                                        submitError = null,
                                    )
                                }
                                onSuccess()
                            } else {
                                _uiState.update {
                                    it.copy(
                                        isSubmitting = false,
                                        submitError = "Unable to reset password. Please try again.",
                                    )
                                }
                            }
                        },
                        onFailure = { error ->
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    submitError = error.message ?: "Failed to reset password. Please try again.",
                                )
                            }
                        },
                    )
                }
            }

            VerificationTokenIntent.ROOM_PASSWORD_RESET -> Unit
        }
    }

    companion object {
        private const val MIN_PASSWORD_LENGTH = 6
    }
}
