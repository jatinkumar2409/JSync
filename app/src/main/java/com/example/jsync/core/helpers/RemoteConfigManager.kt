package com.example.jsync.core.helpers

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.ConfigUpdateListenerRegistration
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

data class AppRemoteConfigState(
    val isMaintenanceMode: Boolean = RemoteConfigManager.DEFAULT_IS_MAINTENANCE_MODE,
    val isTemporarilyClosed: Boolean = RemoteConfigManager.DEFAULT_IS_TEMPORARILY_CLOSED,
    val minimumVersion: Long = RemoteConfigManager.DEFAULT_MINIMUM_VERSION
)

class RemoteConfigManager(
    private val context: Context
) {
    private val remoteConfig: FirebaseRemoteConfig by lazy {
        FirebaseRemoteConfig.getInstance()
    }

    private val _configState = MutableStateFlow(AppRemoteConfigState())
    val configState: StateFlow<AppRemoteConfigState> = _configState.asStateFlow()

    val isMaintenanceMode: Boolean
        get() = _configState.value.isMaintenanceMode

    val isTemporarilyClosed: Boolean
        get() = _configState.value.isTemporarilyClosed

    val minimumVersion: Long
        get() = _configState.value.minimumVersion

    @Volatile
    private var isInitialized = false
    private var configUpdateRegistration: ConfigUpdateListenerRegistration? = null

    fun initialize() {
        if (isInitialized) return
        synchronized(this) {
            if (isInitialized) return
            isInitialized = true
        }

        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val fetchIntervalSeconds = if (isDebuggable) DEBUG_FETCH_INTERVAL_SECONDS else RELEASE_FETCH_INTERVAL_SECONDS

        val configSettings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(fetchIntervalSeconds)
            .build()

        runCatching {
            remoteConfig.setConfigSettingsAsync(configSettings)
                .continueWithTask { remoteConfig.setDefaultsAsync(DEFAULT_VALUES) }
                .addOnCompleteListener {
                    refreshState()
                    fetchAndActivateAsync()
                }

            registerRealtimeListener()
        }.onFailure { error ->
            isInitialized = false
            Log.e(TAG, "Failed to initialize Firebase Remote Config: ${error.message}", error)
        }
    }

    fun fetchAndActivateAsync() {
        runCatching {
            remoteConfig.fetchAndActivate()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Log.d(TAG, "Remote Config fetchAndActivate succeeded (updated=${task.result})")
                    } else {
                        Log.w(TAG, "Remote Config fetchAndActivate failed", task.exception)
                    }
                    refreshState()
                }
        }.onFailure { error ->
            Log.e(TAG, "Error triggering Remote Config fetch: ${error.message}", error)
        }
    }

    suspend fun fetchAndActivate(): Result<Boolean> {
        return try {
            val updated = remoteConfig.fetchAndActivate().await()
            refreshState()
            Result.success(updated)
        } catch (e: Exception) {
            Log.w(TAG, "Remote Config suspend fetchAndActivate failed: ${e.message}", e)
            refreshState()
            Result.failure(e)
        }
    }

    private fun registerRealtimeListener() {
        if (configUpdateRegistration != null) return
        configUpdateRegistration = remoteConfig.addOnConfigUpdateListener(object : ConfigUpdateListener {
            override fun onUpdate(configUpdate: ConfigUpdate) {
                if (configUpdate.updatedKeys.any { it in TRACKED_KEYS }) {
                    remoteConfig.activate().addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            Log.d(TAG, "Activated real-time Remote Config keys: ${configUpdate.updatedKeys}")
                            refreshState()
                        } else {
                            Log.w(TAG, "Failed to activate real-time Remote Config update", task.exception)
                        }
                    }
                }
            }

            override fun onError(error: FirebaseRemoteConfigException) {
                Log.w(TAG, "Real-time Remote Config listener error: ${error.message}", error)
            }
        })
    }

    private fun refreshState() {
        val nextState = AppRemoteConfigState(
            isMaintenanceMode = remoteConfig.getBoolean(KEY_IS_MAINTENANCE_MODE),
            isTemporarilyClosed = remoteConfig.getBoolean(KEY_IS_TEMPORARILY_CLOSED),
            minimumVersion = remoteConfig.getLong(KEY_MINIMUM_VERSION)
        )
        _configState.value = nextState
        Log.d(TAG, "Remote Config state updated: $nextState")
    }

    companion object {
        private const val TAG = "RemoteConfigManager"
        private const val DEBUG_FETCH_INTERVAL_SECONDS = 0L
        private const val RELEASE_FETCH_INTERVAL_SECONDS = 3600L

        const val KEY_IS_MAINTENANCE_MODE = "isMaintenanceMode"
        const val KEY_IS_TEMPORARILY_CLOSED = "isTemporarilyClosed"
        const val KEY_MINIMUM_VERSION = "minimumVersion"

        const val DEFAULT_IS_MAINTENANCE_MODE = false
        const val DEFAULT_IS_TEMPORARILY_CLOSED = false
        const val DEFAULT_MINIMUM_VERSION = 1L

        val DEFAULT_VALUES: Map<String, Any> = mapOf(
            KEY_IS_MAINTENANCE_MODE to DEFAULT_IS_MAINTENANCE_MODE,
            KEY_IS_TEMPORARILY_CLOSED to DEFAULT_IS_TEMPORARILY_CLOSED,
            KEY_MINIMUM_VERSION to DEFAULT_MINIMUM_VERSION
        )

        private val TRACKED_KEYS = DEFAULT_VALUES.keys
    }
}
