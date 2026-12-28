package com.example.jsync.koin

import androidx.room.Room
import com.example.jsync.core.model.MainModel.ModelManager
import com.example.jsync.core.model.MainModel.ModelManagerImpl
import com.example.jsync.data.auth.impls.AuthRepoImplementation
import com.example.jsync.data.auth.impls.EmailVerificationRepoImpl
import com.example.jsync.data.model.ModelRepoImplementation
import com.example.jsync.data.room.JSyncDatabase
import com.example.jsync.data.tasks.impls.AskAiRepoImplementation
import com.example.jsync.data.tasks.impls.MainRepoImplementation
import com.example.jsync.data.tasks.impls.TaskCompletionRepoImpl
import com.example.jsync.data.tasks.impls.TaskRepoImplementation
import com.example.jsync.data.websockets.impls.WebsocketsImpl
import com.example.jsync.domain.auth.repos.AuthRepository
import com.example.jsync.domain.auth.repos.EmailVerificationRepository
import com.example.jsync.domain.model.ModelRepository
import com.example.jsync.domain.tasks.repos.AskAiRepository
import com.example.jsync.domain.tasks.repos.MainRepository
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo
import com.example.jsync.domain.tasks.repos.TaskRepository
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import org.koin.dsl.module

val dataModule = module {
    single<AuthRepository> {
        AuthRepoImplementation(get())
    }
    single<EmailVerificationRepository> {
        EmailVerificationRepoImpl()
    }
    single<TaskRepository>{
        TaskRepoImplementation(get())
    }
    single<WebSocketsRepo> {
        WebsocketsImpl(
            get(),
            get() , get()
        )
    }
    single{
        Room.databaseBuilder(
            get() , JSyncDatabase::class.java , "jsync_db"
        ).fallbackToDestructiveMigration()
            .build()
    }
    single {
        get<JSyncDatabase>().taskDao()
    }
    single {
        get<JSyncDatabase>().taskCompletionDao()
    }
    single {
        get<JSyncDatabase>().taskRoomDao()
    }
    single {
        get<JSyncDatabase>().taskForRoomDao()
    }
    single {
        get<JSyncDatabase>().taskCompletionForRoomDao()
    }
    single {
        get<JSyncDatabase>().taskAssigneeForRoomDao()
    }
    single {
        get<JSyncDatabase>().taskRoomMemberDao()
    }
    single {
        get<JSyncDatabase>().roomUserDao()
    }
    single {
        get<JSyncDatabase>().taskRoomSettingsDao()
    }
    single {
        get<JSyncDatabase>().taskForRoomDiscussionMessageDao()
    }
    single<MainRepository>{
        MainRepoImplementation(
            get() , get() , get() , get(), get() , get()
        )
    }
    single<TaskCompletionRepo>{
        TaskCompletionRepoImpl(
            get() , get() , get() , get() , get()
        )
    }
    single<AskAiRepository>{
        AskAiRepoImplementation()
    }
    single<ModelRepository> {
        ModelRepoImplementation(get())
    }
    single<ModelManager> {
        ModelManagerImpl(get(), get(), get())
    }
    single<com.example.jsync.domain.rooms.repos.RoomsRepository> {
        com.example.jsync.data.rooms.impls.RoomsRepoImplementation(get(), get())
    }
    single<com.example.jsync.domain.tasksForRoom.repos.TaskForRoomRepository> {
        com.example.jsync.data.tasksForRoom.impls.TaskForRoomRepoImpl(get())
    }
    single<com.example.jsync.domain.tasksForRoom.repos.TaskCompletionForRoomRepository> {
        com.example.jsync.data.tasksForRoom.impls.TaskCompletionForRoomRepoImpl(get())
    }
    single<com.example.jsync.domain.tasksForRoom.repos.TaskForRoomDiscussionMessageRepository> {
        com.example.jsync.data.tasksForRoom.impls.TaskForRoomDiscussionMessageRepoImpl(get())
    }
    single<com.example.jsync.domain.sync.repos.SyncRepository> {
        com.example.jsync.data.sync.impls.SyncRepoImpl(get())
    }
    single<com.example.jsync.domain.notifications.repos.NotificationRepository> {
        com.example.jsync.data.notifications.impls.NotificationRepoImpl(get(), get())
    }
    single(createdAtStart = true) {
        com.example.jsync.data.websockets.impls.WebSocketSyncManager(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()
        ).apply {
            startListening()
        }
    }
}
