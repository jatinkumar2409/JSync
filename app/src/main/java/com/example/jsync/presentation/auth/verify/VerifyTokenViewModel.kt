package com.example.jsync.presentation.auth.verify

import androidx.lifecycle.ViewModel
import com.example.jsync.data.models.VerificationTokenPurpose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VerifyTokenUiState(
    val token: String = "",
    val tokenError: String? = null,
    val isVerifying: Boolean = false,
) {
    val isTokenComplete: Boolean
        get() = token.length == TOKEN_LENGTH

    companion object {
        const val TOKEN_LENGTH = 6
    }
}

class VerifyTokenViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(VerifyTokenUiState())
    val uiState: StateFlow<VerifyTokenUiState> = _uiState.asStateFlow()

    fun onTokenChanged(input: String) {
        val sanitized = input.filter { it.isDigit() }.take(VerifyTokenUiState.TOKEN_LENGTH)
        _uiState.update { state ->
            state.copy(
                token = sanitized,
                tokenError = null,
            )
        }
    }

    fun verifyToken(
        purpose: VerificationTokenPurpose,
        onVerified: () -> Unit = {},
    ) {
        val currentToken = _uiState.value.token
        if (currentToken.length != VerifyTokenUiState.TOKEN_LENGTH) {
            _uiState.update {
                it.copy(tokenError = "Please enter the 6-digit verification token")
            }
            return
        }

        // Repository verification call will be wired here per VerificationTokenPurpose.
        onVerified()
    }
}
