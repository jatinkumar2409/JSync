package com.example.jsync.presentation.auth.mainAuth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.TemporaryAuthState
import com.example.jsync.data.models.VerificationTokenPurpose
import com.example.jsync.domain.auth.usecases.GetVerificationTokenUseCase
import com.example.jsync.domain.auth.usecases.SignInUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthScreenViewModel(
    private val getVerificationTokenUseCase: GetVerificationTokenUseCase,
    private val signInUseCase: SignInUseCase,
    private val networkObserver: NetworkObserver,
    private val temporaryAuthState: TemporaryAuthState,
) : ViewModel() {
    private val _networkStatus = MutableStateFlow(false)
    val networkStatus = _networkStatus.asStateFlow()

    init {
        observeNetwork()
    }

    fun signUp(
        name: String,
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val trimmedName = name.trim()
        val trimmedEmail = email.trim()
        temporaryAuthState.setAuthData(
            name = trimmedName,
            email = trimmedEmail,
            password = password,
        )

        viewModelScope.launch {
            val result = getVerificationTokenUseCase.execute(
                email = trimmedEmail,
                purpose = VerificationTokenPurpose.EMAIL_VERIFICATION,
            )
            result.fold(
                onSuccess = { response ->
                    if (response.success) {
                        onSuccess()
                    } else {
                        temporaryAuthState.clear()
                        onError("Unable to send verification code. Please try again.")
                    }
                },
                onFailure = { error ->
                    temporaryAuthState.clear()
                    onError(error.message ?: "Unable to send verification code.")
                },
            )
        }
    }

    fun signIn(email: String, password: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            signInUseCase.signIn(email, password, onSuccess, onError)
        }
    }

    fun observeNetwork() {
        viewModelScope.launch(Dispatchers.IO) {
            networkObserver.observeNetwork().collect { isConnected ->
                _networkStatus.value = isConnected
            }
        }
    }
}
