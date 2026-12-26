package com.example.jsync.presentation.home

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.core.helpers.NotificationHelper
import com.example.jsync.core.helpers.PermissionHelper
import com.example.jsync.core.helpers.prefDatastore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class NotificationPermissionEvent {
    RATIONALE,
    NATIVEDIALOG
}

class HomeViewModel(
    private val permissionHelper: PermissionHelper,
    private val notificationHelper: NotificationHelper,
    private val dataStore: prefDatastore,
) : ViewModel() {

    private val _permissionEvent = MutableSharedFlow<NotificationPermissionEvent>(extraBufferCapacity = 1)
    val permissionEvent: SharedFlow<NotificationPermissionEvent> = _permissionEvent.asSharedFlow()

    fun checkNotificationPermission(shouldShowRationale: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (notificationHelper.isNotificationPermissionGranted()) return
        viewModelScope.launch(Dispatchers.IO) {
        val dontShowRationaleInDatastore = dataStore.dontShowNotificationRationale.first()
            if(dontShowRationaleInDatastore) return@launch
        if (!shouldShowRationale) {
            _permissionEvent.tryEmit(NotificationPermissionEvent.NATIVEDIALOG)
        } else {
                    _permissionEvent.emit(NotificationPermissionEvent.RATIONALE)
                }
            }
        }


    fun onRationaleDismissed(dontShowAgain: Boolean) {
        persistDontShowAgain(dontShowAgain)
    }

    fun onRationaleGrantClicked(context: Context, dontShowAgain: Boolean) {
        persistDontShowAgain(dontShowAgain)
        permissionHelper.openAppSettings(context)
    }

    private fun persistDontShowAgain(dontShowAgain: Boolean) {
        if (!dontShowAgain) return
        viewModelScope.launch {
            dataStore.saveDontShowNotificationRationale(true)
        }
    }
}
