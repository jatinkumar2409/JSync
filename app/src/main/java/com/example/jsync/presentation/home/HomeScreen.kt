package com.example.jsync.presentation.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.jsync.core.helpers.PermissionHelper
import com.example.jsync.core.helpers.ui.PermissionRationaleDialog
import com.example.jsync.presentation.AccountScreen
import com.example.jsync.presentation.MyRoomsScreen
import com.example.jsync.presentation.PersonalTasksScreen
import com.example.jsync.presentation.account.AccountScreen
import com.example.jsync.presentation.account.AccountViewModel
import com.example.jsync.presentation.personalTasks.PersonalTasksScreen
import com.example.jsync.presentation.rooms.myrooms.MyRoomsScreen
import com.example.jsync.ui.theme.blue40
import com.example.jsync.ui.theme.blue80
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onSettingsClicked: () -> Unit,
    onAboutClicked: () -> Unit,
    onAskAiClicked: () -> Unit = {},
    onNewRoomClicked: () -> Unit = {},
    onRoomClicked: (roomId: String) -> Unit = {},
    onPersonalTaskClicked: (taskId: String) -> Unit = {}
) {
    val homeBackStack = rememberNavBackStack(PersonalTasksScreen)
    val currentDestination = homeBackStack.lastOrNull() ?: PersonalTasksScreen
    val context = LocalContext.current
    val permissionHelper: PermissionHelper = koinInject()
    var showPermissionRationale by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(viewModel) {
        launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.permissionEvent.collect { event ->
                when (event) {
                    NotificationPermissionEvent.RATIONALE -> {
                        showPermissionRationale = true
                    }
                    NotificationPermissionEvent.NATIVEDIALOG -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionHelper.askRuntimePermission(
                                launcher = notificationPermissionLauncher,
                                permission = Manifest.permission.POST_NOTIFICATIONS
                            )
                        }
                    }
                }
            }
        }
        val shouldShowRationale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionHelper.shouldShowRationale(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            false
        }
        viewModel.checkNotificationPermission(shouldShowRationale)
    }

    if (showPermissionRationale) {
        PermissionRationaleDialog(
            onCancel = { dontShowAgain ->
                showPermissionRationale = false
                viewModel.onRationaleDismissed(dontShowAgain)
            },
            onGrant = { dontShowAgain ->
                showPermissionRationale = false
                viewModel.onRationaleGrantClicked(context, dontShowAgain)
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = blue80
            ) {
                NavigationBarItem(
                    selected = currentDestination == PersonalTasksScreen,
                    onClick = {
                        if (currentDestination != PersonalTasksScreen) {
                            if (homeBackStack.contains(PersonalTasksScreen)) {
                                while (homeBackStack.lastOrNull() != PersonalTasksScreen && homeBackStack.size > 1) {
                                    homeBackStack.removeLastOrNull()
                                }
                            } else {
                                homeBackStack.add(PersonalTasksScreen)
                            }
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = "Personal Tasks"
                        )
                    },
                    label = { Text("Personal Tasks") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = blue80,
                        selectedTextColor = blue80,
                        indicatorColor = blue40.copy(alpha = 0.2f)
                    )
                )
                NavigationBarItem(
                    selected = currentDestination == MyRoomsScreen,
                    onClick = {
                        if (currentDestination != MyRoomsScreen) {
                            if (homeBackStack.contains(MyRoomsScreen)) {
                                while (homeBackStack.lastOrNull() != MyRoomsScreen && homeBackStack.size > 1) {
                                    homeBackStack.removeLastOrNull()
                                }
                            } else {
                                homeBackStack.add(MyRoomsScreen)
                            }
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.MeetingRoom,
                            contentDescription = "My Rooms"
                        )
                    },
                    label = { Text("My Rooms") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = blue80,
                        selectedTextColor = blue80,
                        indicatorColor = blue40.copy(alpha = 0.2f)
                    )
                )
                NavigationBarItem(
                    selected = currentDestination == AccountScreen,
                    onClick = {
                        if (currentDestination != AccountScreen) {
                            if (homeBackStack.contains(AccountScreen)) {
                                while (homeBackStack.lastOrNull() != AccountScreen && homeBackStack.size > 1) {
                                    homeBackStack.removeLastOrNull()
                                }
                            } else {
                                homeBackStack.add(AccountScreen)
                            }
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Account"
                        )
                    },
                    label = { Text("Account") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = blue80,
                        selectedTextColor = blue80,
                        indicatorColor = blue40.copy(alpha = 0.2f)
                    )
                )
            }
        }
    ) { innerPadding ->
        NavDisplay(
            backStack = homeBackStack,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            entryProvider = entryProvider {
                entry<PersonalTasksScreen> {
                    PersonalTasksScreen(
                        onSettingsClicked = onSettingsClicked,
                        onAboutClicked = onAboutClicked,
                        onAskAiClicked = onAskAiClicked,
                        onTaskClicked = onPersonalTaskClicked
                    )
                }
                entry<MyRoomsScreen> {
                    MyRoomsScreen(
                        navigateToNewRoom = onNewRoomClicked,
                        onRoomClick = onRoomClicked,
                        onBack = null
                    )
                }
                entry<AccountScreen> {
                    val accountViewModel: AccountViewModel = koinViewModel()
                    AccountScreen(
                        viewModel = accountViewModel,
                        onBack = null
                    )
                }
            }
        )
    }
}
