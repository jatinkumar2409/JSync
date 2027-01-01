package com.example.jsync.presentation.rooms.changePassword

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.models.VerificationTokenIntent
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.domain.auth.usecases.GetVerificationTokenUseCase
import com.example.jsync.domain.rooms.usecases.ChangeRoomPasswordUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChangeRoomPasswordUiState(
    val oldPassword: String = "",
    val newPassword: String = "",
    val confirmNewPassword: String = "",
    val isOldPasswordVisible: Boolean = false,
    val isNewPasswordVisible: Boolean = false,
    val isConfirmPasswordVisible: Boolean = false,
    val oldPasswordError: String? = null,
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null,
    val submitError: String? = null,
    val isSubmitting: Boolean = false,
    val isSendingVerification: Boolean = false,
) {
    val isBusy: Boolean
        get() = isSubmitting || isSendingVerification

    val canSubmit: Boolean
        get() = oldPassword.isNotBlank() &&
            newPassword.isNotBlank() &&
            confirmNewPassword.isNotBlank() &&
            !isBusy
}

class ChangeRoomPasswordViewModel(
    private val changeRoomPasswordUseCase: ChangeRoomPasswordUseCase,
    private val getVerificationTokenUseCase: GetVerificationTokenUseCase,
    private val roomUserDao: RoomUserDao,
    private val taskRoomDao: TaskRoomDao,
    private val prefDatastore: prefDatastore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChangeRoomPasswordUiState())
    val uiState: StateFlow<ChangeRoomPasswordUiState> = _uiState.asStateFlow()

    fun onOldPasswordChanged(input: String) {
        _uiState.update {
            it.copy(
                oldPassword = input,
                oldPasswordError = null,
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

    fun toggleOldPasswordVisibility() {
        _uiState.update { it.copy(isOldPasswordVisible = !it.isOldPasswordVisible) }
    }

    fun toggleNewPasswordVisibility() {
        _uiState.update { it.copy(isNewPasswordVisible = !it.isNewPasswordVisible) }
    }

    fun toggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(isConfirmPasswordVisible = !it.isConfirmPasswordVisible) }
    }

    fun changePassword(
        roomId: String,
        onSuccess: () -> Unit = {},
    ) {
        val state = _uiState.value
        if (state.isBusy) return

        val oldErr = if (state.oldPassword.isBlank()) "Old password cannot be empty" else null
        val newErr = if (state.newPassword.isBlank()) "New password cannot be empty" else null
        val confirmErr = when {
            state.confirmNewPassword.isBlank() -> "Please confirm your new password"
            state.confirmNewPassword != state.newPassword -> "Passwords do not match"
            else -> null
        }

        if (oldErr != null || newErr != null || confirmErr != null) {
            _uiState.update {
                it.copy(
                    oldPasswordError = oldErr,
                    newPasswordError = newErr,
                    confirmPasswordError = confirmErr,
                )
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, submitError = null) }

        viewModelScope.launch {
            val result = changeRoomPasswordUseCase.execute(
                roomId = roomId,
                oldPassword = state.oldPassword,
                newPassword = state.newPassword,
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
                            oldPassword = "",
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
                            submitError = error.message ?: "Failed to change room password.",
                        )
                    }
                },
            )
        }
    }

    fun sendForgotPasswordVerification(
        onSuccess: () -> Unit = {},
    ) {
        if (_uiState.value.isBusy) return

        _uiState.update { it.copy(isSendingVerification = true, submitError = null) }

        viewModelScope.launch {
            val userId = prefDatastore.userId.firstOrNull()?.takeIf { it.isNotBlank() }
            val userEmail = userId?.let { roomUserDao.getUserById(it)?.email }?.trim()

            if (userEmail.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isSendingVerification = false,
                        submitError = "Could not find your account email. Please sync your profile and try again.",
                    )
                }
                return@launch
            }

            val result = getVerificationTokenUseCase.execute(
                email = userEmail,
                purpose = VerificationTokenIntent.ROOM_PASSWORD_RESET,
            )
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isSendingVerification = false, submitError = null) }
                    onSuccess()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSendingVerification = false,
                            submitError = error.message ?: "Failed to send verification token.",
                        )
                    }
                },
            )
        }
    }
}
