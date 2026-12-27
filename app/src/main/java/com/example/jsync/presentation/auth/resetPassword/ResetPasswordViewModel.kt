package com.example.jsync.presentation.auth.resetPassword

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ResetPasswordUiState(
    val password: String = "",
    val confirmPassword: String = "",
    val isPasswordVisible: Boolean = false,
    val isConfirmPasswordVisible: Boolean = false,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val isResetting: Boolean = false,
)

class ResetPasswordViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ResetPasswordUiState())
    val uiState: StateFlow<ResetPasswordUiState> = _uiState.asStateFlow()

    fun onPasswordChanged(newPassword: String) {
        _uiState.update { state ->
            state.copy(
                password = newPassword,
                passwordError = null,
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
            )
        }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun toggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(isConfirmPasswordVisible = !it.isConfirmPasswordVisible) }
    }

    fun resetPassword(onResetSuccess: () -> Unit = {}) {
        val state = _uiState.value
        val passwordErr = when {
            state.password.isBlank() -> "Password cannot be empty"
            state.password.length < MIN_PASSWORD_LENGTH -> "Password must be at least $MIN_PASSWORD_LENGTH characters"
            else -> null
        }
        val confirmErr = when {
            state.confirmPassword.isBlank() -> "Please confirm your password"
            state.confirmPassword != state.password -> "Passwords do not match"
            else -> null
        }

        if (passwordErr != null || confirmErr != null) {
            _uiState.update {
                it.copy(
                    passwordError = passwordErr,
                    confirmPasswordError = confirmErr,
                )
            }
            return
        }

        // Repository password reset call will be wired here.
        onResetSuccess()
    }

    companion object {
        private const val MIN_PASSWORD_LENGTH = 6
    }
}
