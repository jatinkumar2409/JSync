package com.example.jsync

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.jsync.core.helpers.AgentSource
import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.domain.model.ModelRepository
import com.example.jsync.domain.sync.usecases.SyncPersonalTasksUseCase
import com.example.jsync.domain.sync.usecases.SyncRoomsUseCase
import com.example.jsync.presentation.AboutScreen
import com.example.jsync.presentation.AddOrEditTaskNavKey
import com.example.jsync.presentation.AgentConversationScreen
import com.example.jsync.presentation.AuthScreen
import com.example.jsync.presentation.HomeScreen
import com.example.jsync.presentation.ModelDownloaderScreen
import com.example.jsync.presentation.NewRoomScreen
import com.example.jsync.presentation.RoomInfoNavKey
import com.example.jsync.presentation.SettingsScreen
import com.example.jsync.presentation.TaskDetailsNavKey
import com.example.jsync.presentation.auth.AuthScreen
import com.example.jsync.presentation.auth.AuthScreenViewModel
import com.example.jsync.presentation.home.HomeScreen
import com.example.jsync.presentation.rooms.newTask.AddOrEditTaskScreen
import com.example.jsync.presentation.rooms.roomInfo.RoomInfoScreen
import com.example.jsync.presentation.settings.SettingsScreen
import com.example.jsync.presentation.settings.SettingsViewModel
import com.example.jsync.presentation.tasks.taskDetails.TaskDetailsScreen
import com.example.jsync.ui.theme.JSyncTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

class MainActivity : ComponentActivity(){
    override fun onCreate(savedInstanceState: Bundle?) {
        val theme = runBlocking {
            prefDatastore(this@MainActivity).uiMode.first() ?: 2
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val systemTheme = remember {
                mutableStateOf(theme)
            }

            val tokenManager = koinInject<manageToken>()
            val networkObserver = koinInject<NetworkObserver>()
            val syncPersonalTasksUC = koinInject<SyncPersonalTasksUseCase>()
            val syncRoomsUC = koinInject<SyncRoomsUseCase>()

            LaunchedEffect(Unit) {
                try {
                    if (tokenManager.hasActiveSession()) {
                        networkObserver.observeNetwork().first { isConnected -> isConnected }
                        val sinceSeq = prefDatastore(this@MainActivity).seq.first()
                        Log.d("MainActivity", "Starting unified sync with sinceSeq=$sinceSeq")

                        val personalResult = syncPersonalTasksUC.execute(sinceSeq = sinceSeq) { err ->
                            Log.e("MainActivity", "Startup personal sync error: $err")
                        }
                        val roomResult = syncRoomsUC.execute(sinceSeq = sinceSeq) { err ->
                            Log.e("MainActivity", "Startup room sync error: $err")
                        }

                        if(personalResult.isSuccess && roomResult.isSuccess){
                            val personalMaxSeq = personalResult.getOrNull()?.maxSeq ?: 0L
                            val roomMaxSeq = roomResult.getOrNull()?.maxSeq ?: 0L
                            val combinedMaxSeq = maxOf(personalMaxSeq, roomMaxSeq)

                            if (combinedMaxSeq > sinceSeq) {
                                prefDatastore(this@MainActivity).saveSeq(combinedMaxSeq)
                                Log.d("MainActivity", "Updated unified DataStore seq to $combinedMaxSeq")
                            }
                        }

                    } else {
                        Log.d("MainActivity", "No active session tokens, skipping startup sync")
                    }
                } catch (e: Exception) {
                    Log.e("MainActivity", "Startup sync error: ${e.message}", e)
                }
            }

            JSyncTheme(darkTheme = if (systemTheme.value == 0) false else if (systemTheme.value == 1) true else isSystemInDarkTheme()) {
                val token = koinInject<manageToken>().getRefreshToken()
                val mainBackStack =
                    rememberNavBackStack(if (token == null) AuthScreen else HomeScreen)
                NavDisplay(
                    backStack = mainBackStack,
                    modifier = Modifier.fillMaxSize(),
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator()
                    ),
                    entryProvider = entryProvider {
                            entry<AuthScreen> {
                                val viewModel = koinViewModel<AuthScreenViewModel>()
                               AuthScreen(viewModel){
                                    mainBackStack.add(HomeScreen)
                                }
                            }
                            entry<HomeScreen> {
                                val modelRepo = koinInject<ModelRepository>()
                                HomeScreen(
                                    onSettingsClicked = {
                                        mainBackStack.add(SettingsScreen)
                                    },
                                    onAboutClicked = {
                                        mainBackStack.add(AboutScreen)
                                    },
                                    onAskAiClicked = {
                                        if (modelRepo.isModelDownloaded()) {
                                            mainBackStack.add(AgentConversationScreen(AgentSource.PERSONAL_TASKS))
                                        } else {
                                            mainBackStack.add(ModelDownloaderScreen(AgentSource.PERSONAL_TASKS))
                                        }
                                    },
                                    onNewRoomClicked = {
                                        mainBackStack.add(NewRoomScreen)
                                    },
                                    onRoomClicked = { roomId ->
                                        mainBackStack.add(com.example.jsync.presentation.RoomTasksNavKey(roomId))
                                    },
                                    onPersonalTaskClicked = { taskId ->
                                        mainBackStack.add(com.example.jsync.presentation.TaskDetailsNavKey(taskId = taskId, roomId = null))
                                    }
                                )
                            }
                            entry<ModelDownloaderScreen> { key ->
                                com.example.jsync.presentation.model.ModelDownloaderScreen(
                                    onContinue = {
                                        mainBackStack.removeLastOrNull()
                                        mainBackStack.add(AgentConversationScreen(key.source, key.roomId))
                                    }
                                )
                            }
                            entry<AgentConversationScreen> { key ->
                                com.example.jsync.presentation.agent.AgentConversationScreen(
                                    source = key.source,
                                    roomId = key.roomId,
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<SettingsScreen> {
                                val viewModel = koinViewModel<SettingsViewModel>()
                                SettingsScreen(viewModel , systemTheme , onLogOut = {
                                    mainBackStack.clear()
                                    mainBackStack.add(AuthScreen)
                                }){
                                   mainBackStack.removeLastOrNull()
                                }
                            }
                            entry<AboutScreen>{
                                com.example.jsync.presentation.about.AboutScreen {
                                    mainBackStack.removeLastOrNull()
                                }
                            }

                            entry<NewRoomScreen> {
                                val newRoomViewModel = koinViewModel<com.example.jsync.presentation.rooms.newroom.NewRoomViewModel>()
                                com.example.jsync.presentation.rooms.newroom.NewRoomScreen(
                                    viewModel = newRoomViewModel,
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<com.example.jsync.presentation.RoomTasksNavKey> { key ->
                                val modelRepo = koinInject<ModelRepository>()
                                com.example.jsync.presentation.rooms.roomTasks.RoomTasksScreen(
                                    roomId = key.roomId,
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    },
                                    onRoomInfoClicked = { roomId ->
                                        mainBackStack.add(com.example.jsync.presentation.RoomInfoNavKey(roomId))
                                    },
                                    onAddTaskClicked = { roomId ->
                                        mainBackStack.add(com.example.jsync.presentation.AddOrEditTaskNavKey(roomId = roomId, taskId = null))
                                    },
                                    onAskAiClicked = { roomId ->
                                        if (modelRepo.isModelDownloaded()) {
                                            mainBackStack.add(AgentConversationScreen(AgentSource.TASK_ROOMS, roomId = roomId))
                                        } else {
                                            mainBackStack.add(ModelDownloaderScreen(AgentSource.TASK_ROOMS, roomId = roomId))
                                        }
                                    },
                                    onEditTaskClicked = { roomId, taskId ->
                                        mainBackStack.add(com.example.jsync.presentation.AddOrEditTaskNavKey(roomId = roomId, taskId = taskId))
                                    },
                                    onTaskClicked = { roomId, taskId ->
                                        mainBackStack.add(com.example.jsync.presentation.TaskDetailsNavKey(taskId = taskId, roomId = roomId))
                                    },
                                    onSettingsClicked = {
                                        mainBackStack.add(SettingsScreen)
                                    },
                                    onAboutClicked = {
                                        mainBackStack.add(AboutScreen)
                                    }
                                )
                            }
                            entry<RoomInfoNavKey> { key ->
                               RoomInfoScreen(
                                    roomId = key.roomId,
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<AddOrEditTaskNavKey> { key ->
                                AddOrEditTaskScreen(
                                    roomId = key.roomId,
                                    taskId = key.taskId,
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<TaskDetailsNavKey> { key ->
                                TaskDetailsScreen(
                                    taskId = key.taskId,
                                    roomId = key.roomId,
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    },
                                    onEditClicked = { taskId, roomId ->
                                        if (roomId != null) {
                                            mainBackStack.add(com.example.jsync.presentation.AddOrEditTaskNavKey(roomId = roomId, taskId = taskId))
                                        }
                                    }
                                )
                            }
                        }
                    )
            }
        }
    }
}

@Preview
@Composable
fun Prev(modifier: Modifier = Modifier) {
    Text(text = "Hello world" , modifier = Modifier.padding(16.dp))
}
