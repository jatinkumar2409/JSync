package com.example.jsync.presentation.home

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.jsync.presentation.MyRoomsScreen
import com.example.jsync.presentation.PersonalTasksScreen
import com.example.jsync.presentation.personalTasks.PersonalTasksScreen
import com.example.jsync.presentation.rooms.myrooms.MyRoomsScreen
import com.example.jsync.ui.theme.blue40
import com.example.jsync.ui.theme.blue80

@Composable
fun HomeScreen(
    onSettingsClicked: () -> Unit,
    onAboutClicked: () -> Unit,
    onAskAiClicked: () -> Unit = {},
    onNewRoomClicked: () -> Unit = {},
    onRoomClicked: (roomId: String) -> Unit = {},
    onPersonalTaskClicked: (taskId: String) -> Unit = {}
) {
    val homeBackStack = rememberNavBackStack(PersonalTasksScreen)
    val currentDestination = homeBackStack.lastOrNull() ?: PersonalTasksScreen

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
                            homeBackStack.add(MyRoomsScreen)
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
            }
        )
    }
}
