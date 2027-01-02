package com.example.jsync.koin

import com.example.jsync.domain.auth.usecases.ChangeNameUseCase
import com.example.jsync.domain.auth.usecases.ChangeProfilePictureUseCase
import com.example.jsync.domain.auth.usecases.GetVerificationTokenUseCase
import com.example.jsync.domain.auth.usecases.SendVerificationTokenAndCreateAccountUseCase
import com.example.jsync.domain.auth.usecases.SignInUseCase
import com.example.jsync.domain.auth.usecases.VerifyTokenAndChangePasswordUseCase
import com.example.jsync.domain.tasks.usecases.AddTaskCompletionUseCase
import com.example.jsync.domain.tasks.usecases.AddTaskUseCase
import com.example.jsync.domain.tasks.usecases.DeleteTaskCompletionUseCase
import com.example.jsync.domain.tasks.usecases.DeleteTaskUseCase
import com.example.jsync.domain.tasks.usecases.GetTasksOfDateUseCase
import com.example.jsync.domain.tasks.usecases.LoadAllTasksUseCase
import com.example.jsync.domain.tasks.usecases.LoadTaskCompletionsServerUseCase
import com.example.jsync.domain.tasks.usecases.LoadTaskCompletionsUseCase
import com.example.jsync.domain.tasks.usecases.LoadTasksServerUseCase
import com.example.jsync.domain.tasks.usecases.LoadTasksUseCase
import com.example.jsync.domain.tasks.usecases.ObserveWebSocketStateUseCase
import com.example.jsync.domain.tasks.usecases.RetryTaskCompletionUseCase
import com.example.jsync.domain.tasks.usecases.RetryTaskUseCase
import com.example.jsync.domain.tasks.usecases.UpdateTaskUseCase
import org.koin.dsl.module

val domainModule = module {
    single {
        SignInUseCase(get(), get(), get(), get(), get(), get())
    }
    single {
        SendVerificationTokenAndCreateAccountUseCase(get(), get(), get(), get(), get())
    }
    single {
        GetVerificationTokenUseCase(get())
    }
    single {
        VerifyTokenAndChangePasswordUseCase(get())
    }
    single {
        com.example.jsync.domain.auth.usecases.LogOutUseCase(get(), get(), get(), get())
    }
    single {
        ChangeProfilePictureUseCase(get(), get(), get(), get())
    }
    single {
        ChangeNameUseCase(get(), get(), get(), get())
    }
    single {
        LoadTasksUseCase(get())
    }
    single {
        AddTaskUseCase(get(), get(), get(), get(), get())
    }
    single {
        UpdateTaskUseCase(get(), get(), get(), get(), get())
    }
    single {
        DeleteTaskUseCase(get(), get(), get(), get(), get())
    }
    single {
        LoadAllTasksUseCase(get())
    }
    single {
        RetryTaskUseCase(get(), get(), get(), get(), get())
    }
    single {
        AddTaskCompletionUseCase(get(), get(), get(), get())
    }
    single {
        DeleteTaskCompletionUseCase(get(), get(), get(), get(), get())
    }
    single {
        LoadTaskCompletionsUseCase(get())
    }
    single {
        RetryTaskCompletionUseCase(get(), get(), get())
    }
    single {
        LoadTasksServerUseCase(get(), get(), get(), get())
    }
    single {
        LoadTaskCompletionsServerUseCase(get())
    }
    single {
        ObserveWebSocketStateUseCase(get())
    }
    single {
        GetTasksOfDateUseCase(get())
    }
    single {
        com.example.jsync.domain.rooms.usecases.LoadRoomsUseCase(get(), get())
    }
    single {
        com.example.jsync.domain.rooms.usecases.LoadRoomsFromServerUseCase(get(), get(), get())
    }
    single {
        com.example.jsync.domain.rooms.usecases.AddRoomUseCase(get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.rooms.usecases.JoinRoomUseCase(get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.rooms.usecases.ChangeRoomPasswordUseCase(get())
    }
    single {
        com.example.jsync.domain.rooms.usecases.VerifyAndResetRoomPasswordUseCase(get())
    }
    single {
        com.example.jsync.domain.rooms.usecases.JoinMemberInRoomUseCase(get(), get())
    }
    single {
        com.example.jsync.domain.rooms.usecases.RemoveAndBlockUserUseCase(get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.RetryTaskForRoomUseCase(get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.RetryTaskCompletionForRoomUseCase(get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.RetryTaskAssigneeForRoomUseCase(get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.RoomTaskPermissionGuard(get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.AddTaskForRoomUseCase(get(), get(), get(), get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.UpdateTaskForRoomUseCase(get(), get(), get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskForRoomUseCase(get(), get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.MarkTaskForRoomCompletionUseCase(get(), get(), get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.AddTaskCompletionForRoomUseCase(get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskCompletionForRoomUseCase(get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.RetryTaskDiscussionMessageForRoomUseCase(get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.AddTaskForRoomDiscussionMessageUseCase(get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.UpdateTaskForRoomDiscussionMessageUseCase(get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.DeleteTaskForRoomDiscussionMessageUseCase(get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.AssignUserToTaskUseCase(get(), get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.RemoveTaskAssignmentUseCase(get(), get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.GetTasksForRoomUseCase(get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.LoadTasksForRoomByDateUseCase(get(), get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.GetRoomCalendarDatesUseCase(get())
    }
    single {
        com.example.jsync.domain.tasksForRoom.usecases.LoadTaskCompletionsForRoomUseCase(get())
    }
    single {
        com.example.jsync.domain.sync.usecases.SyncPersonalTasksUseCase(get(), get(), get(), get(), get())
    }
    single {
        com.example.jsync.domain.sync.usecases.SyncRoomsUseCase(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    single {
        com.example.jsync.domain.sync.usecases.SyncDataUseCase(get(), get(), get(), get(), get())
    }
}
