package com.example.jsync.domain.auth.usecases

import android.content.Context
import android.util.Log
import com.example.jsync.core.helpers.DeviceIdHelper
import com.example.jsync.core.helpers.FirebaseHelper
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.domain.auth.repos.AuthRepository
import com.example.jsync.domain.sync.usecases.SyncPersonalTasksUseCase
import com.example.jsync.domain.sync.usecases.SyncRoomsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SignInUseCase(
    private val context: Context,
    private val authRepo: AuthRepository,
    private val manageToken: manageToken,
    private val prefDatastore: prefDatastore,
    private val syncPersonalTasksUseCase: SyncPersonalTasksUseCase,
    private val syncRoomsUseCase: SyncRoomsUseCase
) {
    suspend fun signIn(
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            val fcmToken = FirebaseHelper.loadFcmTokenSync() ?: ""
            val deviceId = DeviceIdHelper.getDeviceId(context)
            val result = authRepo.signIn(email, password, token = fcmToken, deviceId = deviceId)
            result.onSuccess { tokens ->
                Log.d("SignInUseCase", "SignIn succeeded for userId=${tokens.userId}")
                manageToken.saveTokens(tokens.accessToken, tokens.refreshToken)
                prefDatastore.saveUserId(tokens.userId)
                FirebaseHelper.setUserId(tokens.userId)
                tokens.syncData?.let { data ->
                    withContext(Dispatchers.IO) {
                        syncPersonalTasksUseCase.applyPersonalData(data.personalData)
                        syncRoomsUseCase.applyRoomData(data.roomData)
                        prefDatastore.saveSeq(data.maxSeq)
                        Log.d("SignInUseCase", "Applied sign-in sync data and updated seq to ${data.maxSeq}")
                    }
                }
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
