package com.example.jsync.koin

import com.example.jsync.presentation.agent.AgentConversationViewModel
import com.example.jsync.presentation.auth.AuthScreenViewModel
import com.example.jsync.presentation.personalTasks.PersonalTasksViewModel
import com.example.jsync.presentation.personalTasks.TaskCompletionsViewModel
import com.example.jsync.presentation.personalTasks.TasksViewModel
import com.example.jsync.presentation.model.ModelDownloaderViewModel
import com.example.jsync.presentation.settings.SettingsViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val presentationModule = module {
    single {
        AuthScreenViewModel(get(), get(), get())
    }
    single {
        PersonalTasksViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    single {
        TasksViewModel(get(), get(), get(), get(), get(), get(), get())
    }
    single {
        TaskCompletionsViewModel(get(), get(), get())
    }
    single {
        SettingsViewModel(get(), get())
    }
    single {
        ModelDownloaderViewModel(get())
    }
    viewModel {
        AgentConversationViewModel(get(), get())
    }
    single {
        com.example.jsync.presentation.rooms.myrooms.MyRoomsViewModel(get())
    }
    single {
        com.example.jsync.presentation.rooms.newroom.NewRoomViewModel(get(), get(), get())
    }
    single {
        com.example.jsync.presentation.rooms.roomTasks.TasksForRoomViewModel(get(), get(), get(), get(), get(), get(), get())
    }
    single {
        com.example.jsync.presentation.rooms.roomTasks.TaskCompletionsForRoomViewModel(get(), get(), get())
    }
    single {
        com.example.jsync.presentation.rooms.roomTasks.RoomTasksViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    single {
        com.example.jsync.presentation.rooms.roomInfo.RoomInfoViewModel(
            get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    single {
        com.example.jsync.presentation.rooms.newTask.AddOrEditTaskViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    single {
        com.example.jsync.presentation.tasks.taskDetails.TaskDetailsViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    single {
        com.example.jsync.presentation.tasks.taskDetails.TaskDiscussionViewModel(
            get(), get(), get(), get(), get(), get(), get()
        )
    }
}
