package com.example.jsync.koin

import com.example.jsync.core.helpers.ActiveRoomTracker
import com.example.jsync.core.helpers.AgentService
import com.example.jsync.core.helpers.FirebaseHelper
import com.example.jsync.core.helpers.ModelDownloader
import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.NotificationHelper
import com.example.jsync.core.helpers.PermissionHelper
import com.example.jsync.core.helpers.RemoteConfigManager
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.SyncWorkerForTasks
import com.example.jsync.core.helpers.TemporaryAuthState
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.tools.MainTasksTools
import com.example.jsync.core.tools.TaskForRoomTools
import org.koin.androidx.workmanager.dsl.worker
import org.koin.dsl.module

val helperModule = module {
    single {
        manageToken(get())
    }
    single {
        NetworkObserver(get())
    }
    single {
        prefDatastore(get())
    }
    single {
        TokenAuthenticator(get())
    }
    worker {
        SyncWorkerForTasks(
            get(), get(), get(), get(), get(), get(), get()
        )
    }
    worker {
        com.example.jsync.core.helpers.SyncWorkerForRoomTasks(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    single {
        SyncSchedular(get())
    }
    single {
        ModelDownloader(get())
    }
    single {
        MainTasksTools(
            addTaskUseCase = get(),
            updateTaskUseCase = get(),
            deleteTaskUseCase = get(),
            loadAllTasksUseCase = get(),
            getTasksOfDateUseCase = get(),
            addTaskCompletionUseCase = get(),
            deleteTaskCompletionUseCase = get(),
            loadTaskCompletionsUseCase = get(),
            taskCompletionDao = get(),
            dataStore = get()
        )
    }
    single {
        TaskForRoomTools(
            addTaskForRoomUseCase = get(),
            updateTaskForRoomUseCase = get(),
            deleteTaskForRoomUseCase = get(),
            markTaskForRoomCompletionUseCase = get(),
            getTasksForRoomUseCase = get(),
            loadTasksForRoomByDateUseCase = get(),
            loadTaskCompletionsForRoomUseCase = get(),
            addTaskCompletionForRoomUseCase = get(),
            deleteTaskCompletionForRoomUseCase = get(),
            assignUserToTaskUseCase = get(),
            removeTaskAssignmentUseCase = get(),
            taskRoomDao = get(),
            taskForRoomDao = get(),
            taskCompletionForRoomDao = get(),
            taskAssigneeForRoomDao = get(),
            dataStore = get()
        )
    }
    single {
        FirebaseHelper(get(), get())
    }
    single {
        RemoteConfigManager(get())
    }
    single {
        PermissionHelper()
    }
    single {
        NotificationHelper(get())
    }
    single {
        ActiveRoomTracker()
    }
    single {
        AgentService(get(), get(), get(), get(), get(), get(), get(), get())
    }
    single {
        TemporaryAuthState()
    }
}
