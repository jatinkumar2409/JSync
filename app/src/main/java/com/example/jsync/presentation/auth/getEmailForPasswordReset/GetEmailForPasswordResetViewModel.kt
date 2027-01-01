package com.example.jsync.presentation.auth.getEmailForPasswordReset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.data.models.VerificationTokenIntent
import com.example.jsync.domain.auth.usecases.GetVerificationTokenUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GetEmailForPasswordResetUiState(
    val email: String = "",
    val emailError: String? = null,
    val submitError: String? = null,
    val isSending: Boolean = false,
)

class GetEmailForPasswordResetViewModel(
    private val getVerificationTokenUseCase: GetVerificationTokenUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GetEmailForPasswordResetUiState())
    val uiState: StateFlow<GetEmailForPasswordResetUiState> = _uiState.asStateFlow()

    fun onEmailChanged(newEmail: String) {
        _uiState.update { state ->
            state.copy(
                email = newEmail,
                emailError = null,
                submitError = null,
            )
        }
    }

    fun sendVerificationToken(onTokenSent: (email: String) -> Unit = {}) {
        if (_uiState.value.isSending) return

        val trimmedEmail = _uiState.value.email.trim()
        if (!EMAIL_REGEX.matches(trimmedEmail)) {
            _uiState.update {
                it.copy(emailError = "Please enter a valid email address")
            }
            return
        }

        _uiState.update {
            it.copy(
                isSending = true,
                emailError = null,
                submitError = null,
            )
        }

        viewModelScope.launch {
            val result = getVerificationTokenUseCase.execute(
                email = trimmedEmail,
                purpose = VerificationTokenIntent.ACCOUNT_PASSWORD_RESET,
            )
            result.fold(
                onSuccess = { response ->
                    _uiState.update { it.copy(isSending = false) }
                    if (response.success) {
                        onTokenSent(trimmedEmail)
                    } else {
                        _uiState.update {
                            it.copy(submitError = "Unable to send verification token. Please try again.")
                        }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            submitError = error.message ?: "Unable to send verification token.",
                        )
                    }
                },
            )
        }
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
