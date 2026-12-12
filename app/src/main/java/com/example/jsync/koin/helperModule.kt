package com.example.jsync.koin

import com.example.jsync.core.helpers.ModelDownloader
import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.SyncSchedular
import com.example.jsync.core.helpers.SyncWorkerForTasks
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.tools.MainTasksTools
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
            get(), get(), get(), get(), get(), get(), get(), get()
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
            dataStore = get()
        )
    }
    single {
        com.example.jsync.core.tools.TaskRoomTools(get())
    }
}
