package com.example.jsync.presentation.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import com.example.jsync.core.helpers.AppRemoteConfigState

private val IndismissableDialogProperties = DialogProperties(
    dismissOnBackPress = false,
    dismissOnClickOutside = false
)

@Composable
fun AppStatusDialogs(
    remoteConfigState: AppRemoteConfigState,
    currentVersionCode: Long,
    onUpdateClicked: (() -> Unit)? = null
) {
    val context = LocalContext.current

    when {
        remoteConfigState.isMaintenanceMode -> MaintenanceModeDialog()
        remoteConfigState.isTemporarilyClosed -> TemporarilyClosedDialog()
        currentVersionCode < remoteConfigState.minimumVersion -> ForceUpdateDialog(
            onUpdateClicked = onUpdateClicked ?: { openPlayStore(context) }
        )
    }
}

@Composable
fun MaintenanceModeDialog() {
    AlertDialog(
        onDismissRequest = {},
        properties = IndismissableDialogProperties,
        title = { Text("Maintenance Mode") },
        text = { Text("App is in maintenance mode and can't be used. Please try again later.") },
        confirmButton = {}
    )
}

@Composable
fun TemporarilyClosedDialog() {
    AlertDialog(
        onDismissRequest = {},
        properties = IndismissableDialogProperties,
        title = { Text("Temporarily Closed") },
        text = { Text("App is temporarily closed down due to unforeseen circumstances.") },
        confirmButton = {}
    )
}

@Composable
fun ForceUpdateDialog(
    onUpdateClicked: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        properties = IndismissableDialogProperties,
        title = { Text("Update Required") },
        text = { Text("App got an update. Please update it in the Play Store.") },
        confirmButton = {
            Button(onClick = onUpdateClicked) {
                Text("Update")
            }
        }
    )
}

private fun openPlayStore(context: Context) {
    val packageName = context.packageName
    val marketIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("market://details?id=$packageName")
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(marketIntent)
    } catch (_: ActivityNotFoundException) {
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(webIntent) }
    }
}
