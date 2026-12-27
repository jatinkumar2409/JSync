package com.example.jsync.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.data.room.Daos.RoomUserDao
import com.example.jsync.domain.auth.usecases.ChangeNameUseCase
import com.example.jsync.domain.auth.usecases.ChangeProfilePictureUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountUiState(
    val initialName: String = "",
    val name: String = "",
    val email: String = "",
    val profileUrl: String? = null,
    val isUploadingImage: Boolean = false,
    val isSavingName: Boolean = false,
    val showNameError: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
) {
    val hasNameChanges: Boolean
        get() = name.trim() != initialName.trim()
}

class AccountViewModel(
    private val changeProfilePictureUseCase: ChangeProfilePictureUseCase,
    private val changeNameUseCase: ChangeNameUseCase,
    private val roomUserDao: RoomUserDao,
    private val prefDatastore: prefDatastore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    init {
        loadCurrentUser()
    }

    private fun loadCurrentUser() {
        viewModelScope.launch(Dispatchers.IO) {
            val userId = prefDatastore.userId.firstOrNull() ?: return@launch
            val user = roomUserDao.getUserById(userId) ?: return@launch
            _uiState.update { state ->
                state.copy(
                    initialName = user.name,
                    name = if (state.hasNameChanges) state.name else user.name,
                    email = user.email,
                    profileUrl = user.profile,
                )
            }
        }
    }

    fun onNameChanged(newName: String) {
        _uiState.update { state ->
            state.copy(
                name = newName,
                showNameError = if (state.showNameError && newName.trim().length >= 2) false else state.showNameError,
            )
        }
    }

    fun onProfileImagePicked(imageBytes: ByteArray) {
        if (_uiState.value.isUploadingImage) return

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isUploadingImage = true,
                    errorMessage = null,
                    successMessage = null,
                )
            }

            val result = changeProfilePictureUseCase.execute(
                imageBytes = imageBytes,
                fileName = "profile.jpg",
                contentType = "image/jpeg",
            )

            result.fold(
                onSuccess = { newProfileUrl ->
                    _uiState.update {
                        it.copy(
                            profileUrl = newProfileUrl,
                            isUploadingImage = false,
                            successMessage = "Profile picture updated successfully.",
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isUploadingImage = false,
                            errorMessage = error.message ?: "Failed to upload profile picture.",
                        )
                    }
                },
            )
        }
    }

    fun onImageReadFailed() {
        _uiState.update {
            it.copy(errorMessage = "Unable to read the selected image.")
        }
    }

    fun saveName() {
        val currentState = _uiState.value
        val trimmedName = currentState.name.trim()
        if (trimmedName.length < 2) {
            _uiState.update { it.copy(showNameError = true) }
            return
        }
        if (currentState.isSavingName || !currentState.hasNameChanges) return

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isSavingName = true,
                    showNameError = false,
                    errorMessage = null,
                    successMessage = null,
                )
            }

            val result = changeNameUseCase.execute(trimmedName)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            initialName = trimmedName,
                            name = trimmedName,
                            isSavingName = false,
                            successMessage = "Name updated successfully.",
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSavingName = false,
                            errorMessage = error.message ?: "Failed to update name.",
                        )
                    }
                },
            )
        }
    }

    fun resetChanges() {
        _uiState.update {
            it.copy(
                name = it.initialName,
                showNameError = false,
                errorMessage = null,
                successMessage = null,
            )
        }
    }

    fun clearMessages() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                successMessage = null,
            )
        }
    }
}
