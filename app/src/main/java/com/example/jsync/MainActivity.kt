package com.example.jsync

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.jsync.core.helpers.AgentSource
import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.RemoteConfigManager
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.domain.model.ModelRepository
import com.example.jsync.domain.sync.usecases.SyncDataUseCase
import com.example.jsync.data.models.VerificationTokenIntent
import com.example.jsync.presentation.AboutScreen
import com.example.jsync.presentation.AddOrEditTaskNavKey
import com.example.jsync.presentation.AgentConversationScreen
import com.example.jsync.presentation.AuthScreen
import com.example.jsync.presentation.ChangeRoomPasswordNavKey
import com.example.jsync.presentation.GetEmailForPasswordResetNavKey
import com.example.jsync.presentation.HomeScreen
import com.example.jsync.presentation.ModelDownloaderScreen
import com.example.jsync.presentation.NewRoomScreen
import com.example.jsync.presentation.ResetRoomPasswordNavKey
import com.example.jsync.presentation.RoomInfoNavKey
import com.example.jsync.presentation.RoomTasksNavKey
import com.example.jsync.presentation.SettingsScreen
import com.example.jsync.presentation.TaskDetailsNavKey
import com.example.jsync.presentation.VerifyTokenAndResetPasswordNavKey
import com.example.jsync.presentation.auth.getEmailForPasswordReset.GetEmailForPasswordResetScreen
import com.example.jsync.presentation.auth.mainAuth.AuthScreen
import com.example.jsync.presentation.auth.mainAuth.AuthScreenViewModel
import com.example.jsync.presentation.auth.verify.VerifyTokenAndResetPasswordScreen
import com.example.jsync.presentation.components.AppStatusDialogs
import com.example.jsync.presentation.home.HomeScreen
import com.example.jsync.presentation.home.HomeViewModel
import com.example.jsync.presentation.model.ModelDownloaderScreen
import com.example.jsync.presentation.rooms.newTask.AddOrEditTaskScreen
import com.example.jsync.presentation.rooms.roomInfo.RoomInfoScreen
import com.example.jsync.presentation.rooms.roomTasks.RoomTasksScreen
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
            val syncDataUC = koinInject<SyncDataUseCase>()
            val dataStore = koinInject<prefDatastore>()
            val remoteConfigManager = koinInject<RemoteConfigManager>()
            val remoteConfigState by remoteConfigManager.configState.collectAsStateWithLifecycle()
            val currentVersionCode = remember {
                runCatching {
                    val packageInfo = packageManager.getPackageInfo(packageName, 0)
                    PackageInfoCompat.getLongVersionCode(packageInfo)
                }.getOrDefault(1L)
            }

            LaunchedEffect(Unit) {
                try {
                    if (tokenManager.hasActiveSession()) {
                        networkObserver.observeNetwork().first { isConnected -> isConnected }
                        val sinceSeq = dataStore.seq.first()
                        Log.d("MainActivity", "Starting unified sync with sinceSeq=$sinceSeq")

                        val result = syncDataUC.execute(sinceSeq = sinceSeq) { err ->
                            Log.e("MainActivity", "Startup unified sync error: $err")
                        }
                        result.onSuccess { data ->
                            Log.d("MainActivity", "Unified sync succeeded with maxSeq=${data.maxSeq}")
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
                                AuthScreen(
                                    viewModel = viewModel,
                                    navigateToVerifyEmail = {
                                        mainBackStack.add(
                                            VerifyTokenAndResetPasswordNavKey(
                                                purpose = VerificationTokenIntent.EMAIL_VERIFICATION,
                                            ),
                                        )
                                    },
                                    navigateToForgotPassword = {
                                        mainBackStack.add(GetEmailForPasswordResetNavKey)
                                    },
                                    navigateToHome = {
                                        mainBackStack.clear()
                                        mainBackStack.add(HomeScreen)
                                    },
                                )
                            }
                            entry<GetEmailForPasswordResetNavKey> {
                                GetEmailForPasswordResetScreen(
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    },
                                    onTokenSent = {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Verification code sent to your email",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        mainBackStack.add(
                                            VerifyTokenAndResetPasswordNavKey(
                                                purpose = VerificationTokenIntent.ACCOUNT_PASSWORD_RESET,
                                            ),
                                        )
                                    },
                                )
                            }
                            entry<VerifyTokenAndResetPasswordNavKey> { key ->
                                VerifyTokenAndResetPasswordScreen(
                                    purpose = key.purpose,
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    },
                                    onVerified = {
                                        if (key.purpose == VerificationTokenIntent.EMAIL_VERIFICATION) {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Account Created Successfully",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                            mainBackStack.clear()
                                            mainBackStack.add(HomeScreen)
                                        } else {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Password reset successfully. Please sign in.",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                            mainBackStack.clear()
                                            mainBackStack.add(AuthScreen)
                                        }
                                    },
                                )
                            }
                            entry<HomeScreen> {
                                val modelRepo = koinInject<ModelRepository>()
                                val viewModel = koinViewModel<HomeViewModel>()
                                HomeScreen(
                                    viewModel = viewModel,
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
                                        mainBackStack.add(RoomTasksNavKey(roomId))
                                    },
                                    onPersonalTaskClicked = { taskId ->
                                        mainBackStack.add(TaskDetailsNavKey(taskId = taskId, roomId = null))
                                    }
                                )
                            }
                            entry<ModelDownloaderScreen> { key ->
                                ModelDownloaderScreen(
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
                            entry<RoomTasksNavKey> { key ->
                                val modelRepo = koinInject<ModelRepository>()
                                RoomTasksScreen(
                                    roomId = key.roomId,
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    },
                                    onRoomInfoClicked = { roomId ->
                                        mainBackStack.add(RoomInfoNavKey(roomId))
                                    },
                                    onAddTaskClicked = { roomId ->
                                        mainBackStack.add(AddOrEditTaskNavKey(roomId = roomId, taskId = null))
                                    },
                                    onAskAiClicked = { roomId ->
                                        if (modelRepo.isModelDownloaded()) {
                                            mainBackStack.add(AgentConversationScreen(AgentSource.TASK_ROOMS, roomId = roomId))
                                        } else {
                                            mainBackStack.add(ModelDownloaderScreen(AgentSource.TASK_ROOMS, roomId = roomId))
                                        }
                                    },
                                    onEditTaskClicked = { roomId, taskId ->
                                        mainBackStack.add(AddOrEditTaskNavKey(roomId = roomId, taskId = taskId))
                                    },
                                    onTaskClicked = { roomId, taskId ->
                                        mainBackStack.add(TaskDetailsNavKey(taskId = taskId, roomId = roomId))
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
                                    },
                                    onChangePasswordClicked = { roomId ->
                                        mainBackStack.add(ChangeRoomPasswordNavKey(roomId))
                                    }
                                )
                            }
                            entry<ChangeRoomPasswordNavKey> { key ->
                                com.example.jsync.presentation.rooms.changePassword.ChangeRoomPasswordScreen(
                                    roomId = key.roomId,
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    },
                                    onPasswordChanged = {
                                        mainBackStack.removeLastOrNull()
                                    },
                                    onForgotPasswordTokenSent = {
                                        mainBackStack.add(ResetRoomPasswordNavKey(key.roomId))
                                    }
                                )
                            }
                            entry<ResetRoomPasswordNavKey> { key ->
                                com.example.jsync.presentation.rooms.resetPassword.ResetRoomPasswordScreen(
                                    roomId = key.roomId,
                                    onBack = {
                                        mainBackStack.removeLastOrNull()
                                    },
                                    onResetSuccess = {
                                        mainBackStack.removeLastOrNull()
                                        if (mainBackStack.lastOrNull() is ChangeRoomPasswordNavKey) {
                                            mainBackStack.removeLastOrNull()
                                        }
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

                AppStatusDialogs(
                    remoteConfigState = remoteConfigState,
                    currentVersionCode = currentVersionCode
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
