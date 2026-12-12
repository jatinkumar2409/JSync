package com.example.jsync.data.websockets.impls

import android.util.Log
import com.example.jsync.core.helpers.toTaskAssigneeForRoom
import com.example.jsync.core.helpers.toTaskCompletion
import com.example.jsync.core.helpers.toTaskEntity
import com.example.jsync.core.helpers.toTaskRoom
import com.example.jsync.data.models.AddMemberToRoomMessage
import com.example.jsync.data.models.AddTaskCompletionForRoomMessage
import com.example.jsync.data.models.AddTaskForRoomMessage
import com.example.jsync.data.models.AssignTaskMessage
import com.example.jsync.data.models.DeleteTaskCompletionForRoomMessage
import com.example.jsync.data.models.DeleteTaskCompletionMessage
import com.example.jsync.data.models.DeleteTaskForRoomMessage
import com.example.jsync.data.models.DeleteTaskMessage
import com.example.jsync.data.models.ErrorForDeleteTaskMessage
import com.example.jsync.data.models.ErrorForTaskCompletionMessage
import com.example.jsync.data.models.ErrorForTaskMessage
import com.example.jsync.data.models.ErrorForUpdateTaskMessage
import com.example.jsync.data.models.ErrorMessage
import com.example.jsync.data.models.JoinMemberMessage
import com.example.jsync.data.models.PingMessage
import com.example.jsync.data.models.PongMessage
import com.example.jsync.data.models.RemoveMemberFromRoomMessage
import com.example.jsync.data.models.RemoveMemberMessage
import com.example.jsync.data.models.TaskCompletionMessage
import com.example.jsync.data.models.TaskMessage
import com.example.jsync.data.models.UnassignTaskMessage
import com.example.jsync.data.models.UpdateRoomMessage
import com.example.jsync.data.models.UpdateTaskForRoomMessage
import com.example.jsync.data.models.UpdateTaskMessage
import com.example.jsync.data.models.WebsocketMessage
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.Daos.TaskRoomMemberDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskRoom
import com.example.jsync.domain.rooms.usecases.JoinMemberInRoomUseCase
import com.example.jsync.domain.tasks.repos.MainRepository
import com.example.jsync.domain.tasks.repos.TaskCompletionRepo
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class WebSocketSyncManager(
    private val webSocketsRepo: WebSocketsRepo,
    private val mainRepo: MainRepository,
    private val taskCompletionRepo: TaskCompletionRepo,
    private val taskRoomDao: TaskRoomDao,
    private val taskAssigneeForRoomDao: TaskAssigneeForRoomDao,
    private val taskRoomMemberDao: TaskRoomMemberDao,
    private val joinMemberInRoomUseCase: JoinMemberInRoomUseCase
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _errorEvents = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val errorEvents: SharedFlow<String> = _errorEvents.asSharedFlow()

    fun startListening() {
        scope.launch(Dispatchers.IO) {
            Log.d("WebSocketSyncManager", "Starting WebSocketSyncManager listener loop...")
            webSocketsRepo.messages.collect { message ->
                Log.d("WebSocketSyncManager", "Received WebSocket message: $message")
                try {
                    handleMessage(message)
                } catch (e: Exception) {
                    Log.e("WebSocketSyncManager", "Error handling message $message: ${e.message}", e)
                }
            }
        }
    }

    private suspend fun handleMessage(message: WebsocketMessage) {
        when (message) {
            is TaskMessage -> {
                mainRepo.upsertSyncedTask(message.task.toTaskEntity(SYNC_STATE.SYNCED))
            }
            is UpdateTaskMessage -> {
                mainRepo.upsertSyncedTask(message.task.toTaskEntity(SYNC_STATE.SYNCED))
            }
            is DeleteTaskMessage -> {
                mainRepo.deleteSyncedTask(message.task.toTaskEntity(SYNC_STATE.SYNCED))
            }
            is TaskCompletionMessage -> {
                taskCompletionRepo.upsertSyncedTaskCompletion(message.taskCompletion.toTaskCompletion(SYNC_STATE.SYNCED))
            }
            is DeleteTaskCompletionMessage -> {
                taskCompletionRepo.deleteSyncedTaskCompletion(message.taskCompletion.toTaskCompletion(SYNC_STATE.SYNCED))
            }

            // Room Tasks & Completions
            is AddTaskForRoomMessage -> {
                mainRepo.upsertSyncedTask(message.task.toTaskEntity(SYNC_STATE.SYNCED))
            }
            is UpdateTaskForRoomMessage -> {
                mainRepo.upsertSyncedTask(message.task.toTaskEntity(SYNC_STATE.SYNCED))
            }
            is DeleteTaskForRoomMessage -> {
                mainRepo.deleteSyncedTask(message.task.toTaskEntity(SYNC_STATE.SYNCED))
            }
            is AddTaskCompletionForRoomMessage -> {
                taskCompletionRepo.upsertSyncedTaskCompletion(message.taskCompletion.toTaskCompletion(SYNC_STATE.SYNCED))
            }
            is DeleteTaskCompletionForRoomMessage -> {
                taskCompletionRepo.deleteSyncedTaskCompletion(message.taskCompletion.toTaskCompletion(SYNC_STATE.SYNCED))
            }

            // Room Assignees
            is AssignTaskMessage -> {
                val roomId = message.taskRoomId.ifBlank { message.assignment.taskRoomId }
                ensureTaskRoomExists(roomId)
                taskAssigneeForRoomDao.upsertAssignee(message.assignment.toTaskAssigneeForRoom(SYNC_STATE.SYNCED))
            }
            is UnassignTaskMessage -> {
                taskAssigneeForRoomDao.deleteAssigneeByIds(
                    taskRoomId = message.roomId.ifBlank { message.taskRoomId },
                    taskForRoomId = message.taskForRoomId,
                    assigneeId = message.assigneeId
                )
            }

            // Room Members
            is JoinMemberMessage -> {
                val roomId = message.taskRoomId.ifBlank { message.member.taskRoomId }
                ensureTaskRoomExists(roomId)
                joinMemberInRoomUseCase.execute(message)
            }
            is AddMemberToRoomMessage -> {
                val roomId = message.taskRoomId.ifBlank { message.member.taskRoomId }
                ensureTaskRoomExists(roomId)
                joinMemberInRoomUseCase.execute(
                    taskRoomId = roomId,
                    memberDTO = message.member,
                    userDTO = message.user
                )
            }
            is RemoveMemberMessage -> {
                taskRoomMemberDao.deleteMemberByIds(message.member.memberId, message.taskRoomId.ifBlank { message.member.taskRoomId })
            }
            is RemoveMemberFromRoomMessage -> {
                taskRoomMemberDao.deleteMemberByIds(message.member.memberId, message.taskRoomId.ifBlank { message.member.taskRoomId })
            }
            is UpdateRoomMessage -> {
                taskRoomDao.upsertTaskRoom(message.room.toTaskRoom(SYNC_STATE.SYNCED))
            }

            // Error & Status Messages
            is ErrorForTaskMessage -> {
                message.error?.let { err ->
                    if (!err.lowercase().contains("stale")) _errorEvents.emit(err)
                }
                message.task?.let { mainRepo.upsertSyncedTask(it.toTaskEntity(SYNC_STATE.TO_BE_CREATED)) }
            }
            is ErrorForUpdateTaskMessage -> {
                message.error?.let { err ->
                    if (!err.lowercase().contains("stale")) _errorEvents.emit(err)
                }
                message.task?.let { mainRepo.upsertSyncedTask(it.toTaskEntity(SYNC_STATE.TO_BE_UPDATED)) }
            }
            is ErrorForDeleteTaskMessage -> {
                message.error?.let { err ->
                    if (!err.lowercase().contains("stale")) _errorEvents.emit(err)
                }
                message.task?.let { mainRepo.upsertSyncedTask(it.toTaskEntity(SYNC_STATE.TO_BE_DELETED)) }
            }
            is ErrorMessage -> {
                _errorEvents.emit(message.error)
            }

            is PingMessage, PongMessage, is ErrorForTaskCompletionMessage -> {}
        }
    }

    private suspend fun ensureTaskRoomExists(roomId: String) {
        if (roomId.isBlank()) return
        val existingRoom = taskRoomDao.getTaskRoomById(roomId)
        if (existingRoom == null) {
            Log.w("WebSocketSyncManager", "Room $roomId not found in local DB. Creating placeholder TaskRoom to avoid Foreign Key constraint crash...")
            val placeholderRoom = TaskRoom(
                id = roomId,
                creatorId = "",
                title = "",
                password = "",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                syncState = SYNC_STATE.SYNCED
            )
            taskRoomDao.upsertTaskRoom(placeholderRoom)
        }
    }
}
