package com.example.jsync.koin

import com.example.jsync.presentation.agent.AgentConversationViewModel
import com.example.jsync.presentation.auth.getEmailForPasswordReset.GetEmailForPasswordResetViewModel
import com.example.jsync.presentation.auth.mainAuth.AuthScreenViewModel
import com.example.jsync.presentation.auth.verify.VerifyTokenViewModel
import com.example.jsync.presentation.home.HomeViewModel
import com.example.jsync.presentation.personalTasks.PersonalTasksViewModel
import com.example.jsync.presentation.personalTasks.TaskCompletionsViewModel
import com.example.jsync.presentation.personalTasks.TasksViewModel
import com.example.jsync.presentation.model.ModelDownloaderViewModel
import com.example.jsync.presentation.settings.SettingsViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val presentationModule = module {
    viewModel {
        HomeViewModel(get(), get(), get())
    }
    viewModel {
        AuthScreenViewModel(get(), get(), get(), get())
    }
    viewModel {
        VerifyTokenViewModel(get(), get(), get())
    }
    viewModel {
        GetEmailForPasswordResetViewModel(get())
    }
    viewModel {
        PersonalTasksViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    viewModel {
        TasksViewModel(get(), get(), get(), get(), get())
    }
    viewModel {
        TaskCompletionsViewModel(get(), get(), get())
    }
    viewModel {
        SettingsViewModel(get(), get())
    }
    viewModel {
        com.example.jsync.presentation.account.AccountViewModel(get(), get(), get(), get())
    }
    viewModel {
        ModelDownloaderViewModel(get())
    }
    viewModel {
        AgentConversationViewModel(get())
    }
    viewModel {
        com.example.jsync.presentation.rooms.myrooms.MyRoomsViewModel(get(), get(), get())
    }
    viewModel {
        com.example.jsync.presentation.rooms.newroom.NewRoomViewModel(get(), get(), get())
    }
    viewModel {
        com.example.jsync.presentation.rooms.roomTasks.TasksForRoomViewModel(get(), get(), get(), get(), get(), get(), get())
    }
    viewModel {
        com.example.jsync.presentation.rooms.roomTasks.TaskCompletionsForRoomViewModel(get(), get(), get())
    }
    viewModel {
        com.example.jsync.presentation.rooms.roomTasks.RoomTasksViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    viewModel {
        com.example.jsync.presentation.rooms.roomInfo.RoomInfoViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    viewModel {
        com.example.jsync.presentation.rooms.changePassword.ChangeRoomPasswordViewModel(
            get(), get(), get(), get(), get()
        )
    }
    viewModel {
        com.example.jsync.presentation.rooms.resetPassword.ResetRoomPasswordViewModel(
            get(), get()
        )
    }
    viewModel {
        com.example.jsync.presentation.rooms.newTask.AddOrEditTaskViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    viewModel {
        com.example.jsync.presentation.tasks.taskDetails.TaskDetailsViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    viewModel {
        com.example.jsync.presentation.tasks.taskDetails.TaskDiscussionViewModel(
            get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
}
