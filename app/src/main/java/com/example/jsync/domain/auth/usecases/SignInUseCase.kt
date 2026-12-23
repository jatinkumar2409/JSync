package com.example.jsync.domain.auth.usecases

import android.util.Log
import com.example.jsync.core.helpers.FirebaseHelper
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.domain.auth.repos.AuthRepository

class SignInUseCase(
    private val authRepo: AuthRepository,
    private val manageToken: manageToken,
    private val prefDatastore: prefDatastore
) {
    suspend fun signIn(
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            val fcmToken = FirebaseHelper.loadFcmTokenSync() ?: ""
            val result = authRepo.signIn(email, password, token = fcmToken)
            result.onSuccess { tokens ->
                Log.d("SignInUseCase", "SignIn tokens: $tokens")
                manageToken.saveTokens(tokens.accessToken, tokens.refreshToken)
                prefDatastore.saveUserId(tokens.userId)
                onSuccess()
            }
            result.onFailure { error ->
                onError(error.message.toString())
            }
        } catch (e: Exception) {
            onError(e.message.toString())
        }
    }
}
