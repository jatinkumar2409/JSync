package com.example.jsync.presentation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object AuthScreen : NavKey

@Serializable
data object HomeScreen : NavKey

@Serializable
data object SettingsScreen : NavKey

@Serializable
data object AboutScreen : NavKey

@Serializable
data object ModelDownloaderScreen : NavKey

@Serializable
data object AgentConversationScreen : NavKey

@Serializable
data object PersonalTasksScreen : NavKey

@Serializable
data object MyRoomsScreen : NavKey

@Serializable
data object NewRoomScreen : NavKey

@Serializable
data class RoomTasksNavKey(val roomId: String) : NavKey

@Serializable
data class RoomInfoNavKey(val roomId: String) : NavKey

@Serializable
data class AddOrEditTaskNavKey(val roomId: String, val taskId: String? = null) : NavKey

@Serializable
data class TaskDetailsNavKey(val taskId: String, val roomId: String? = null) : NavKey
