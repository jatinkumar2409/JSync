package com.example.jsync.presentation.rooms.resetPassword

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.domain.rooms.usecases.VerifyAndResetRoomPasswordUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ResetRoomPasswordUiState(
    val token: String = "",
    val newPassword: String = "",
    val confirmNewPassword: String = "",
    val isNewPasswordVisible: Boolean = false,
    val isConfirmPasswordVisible: Boolean = false,
    val tokenError: String? = null,
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null,
    val submitError: String? = null,
    val isSubmitting: Boolean = false,
) {
    val canSubmit: Boolean
        get() = token.isNotBlank() &&
            newPassword.isNotBlank() &&
            confirmNewPassword.isNotBlank() &&
            !isSubmitting
}

class ResetRoomPasswordViewModel(
    private val verifyAndResetRoomPasswordUseCase: VerifyAndResetRoomPasswordUseCase,
    private val taskRoomDao: TaskRoomDao,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ResetRoomPasswordUiState())
    val uiState: StateFlow<ResetRoomPasswordUiState> = _uiState.asStateFlow()

    fun onTokenChanged(input: String) {
        _uiState.update {
            it.copy(
                token = input,
                tokenError = null,
                submitError = null,
            )
        }
    }

    fun onNewPasswordChanged(input: String) {
        _uiState.update {
            it.copy(
                newPassword = input,
                newPasswordError = null,
                confirmPasswordError = null,
                submitError = null,
            )
        }
    }

    fun onConfirmNewPasswordChanged(input: String) {
        _uiState.update {
            it.copy(
                confirmNewPassword = input,
                confirmPasswordError = null,
                submitError = null,
            )
        }
    }

    fun toggleNewPasswordVisibility() {
        _uiState.update { it.copy(isNewPasswordVisible = !it.isNewPasswordVisible) }
    }

    fun toggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(isConfirmPasswordVisible = !it.isConfirmPasswordVisible) }
    }

    fun verifyAndChangePassword(
        roomId: String,
        onSuccess: () -> Unit = {},
    ) {
        val state = _uiState.value
        if (state.isSubmitting) return

        val trimmedToken = state.token.trim()
        val tokenErr = if (trimmedToken.isEmpty()) "Verification token is required" else null
        val passwordErr = if (state.newPassword.isBlank()) "New password cannot be empty" else null
        val confirmErr = when {
            state.confirmNewPassword.isBlank() -> "Please confirm your new password"
            state.confirmNewPassword != state.newPassword -> "Passwords do not match"
            else -> null
        }

        if (tokenErr != null || passwordErr != null || confirmErr != null) {
            _uiState.update {
                it.copy(
                    tokenError = tokenErr,
                    newPasswordError = passwordErr,
                    confirmPasswordError = confirmErr,
                )
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, submitError = null) }

        viewModelScope.launch {
            val result = verifyAndResetRoomPasswordUseCase.execute(
                roomId = roomId,
                token = trimmedToken,
                password = state.newPassword,
            )
            result.fold(
                onSuccess = {
                    val room = taskRoomDao.getTaskRoomById(roomId)
                    if (room != null) {
                        taskRoomDao.upsertTaskRoom(room.copy(password = state.newPassword))
                    }
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            token = "",
                            newPassword = "",
                            confirmNewPassword = "",
                            submitError = null,
                        )
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            submitError = error.message ?: "Failed to reset room password.",
                        )
                    }
                },
            )
        }
    }
}
