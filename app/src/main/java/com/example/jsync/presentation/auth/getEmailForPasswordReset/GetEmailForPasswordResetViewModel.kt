package com.example.jsync.presentation.auth.getEmailForPasswordReset

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GetEmailForPasswordResetUiState(
    val email: String = "",
    val emailError: String? = null,
    val isSending: Boolean = false,
)

class GetEmailForPasswordResetViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GetEmailForPasswordResetUiState())
    val uiState: StateFlow<GetEmailForPasswordResetUiState> = _uiState.asStateFlow()

    fun onEmailChanged(newEmail: String) {
        _uiState.update { state ->
            state.copy(
                email = newEmail,
                emailError = null,
            )
        }
    }

    fun sendVerificationToken(onTokenSent: (email: String) -> Unit = {}) {
        val trimmedEmail = _uiState.value.email.trim()
        if (!EMAIL_REGEX.matches(trimmedEmail)) {
            _uiState.update {
                it.copy(emailError = "Please enter a valid email address")
            }
            return
        }

        // Repository request to send password reset token will be wired here.
        onTokenSent(trimmedEmail)
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
