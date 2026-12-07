package com.example.jsync.domain.sync.usecases

import android.util.Log
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.prefDatastore
import com.example.jsync.core.helpers.toTaskCompletion
import com.example.jsync.core.helpers.toTaskEntity
import com.example.jsync.data.models.PersonalSyncDataDTO
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.domain.sync.repos.SyncRepository
import kotlinx.coroutines.flow.first

class SyncPersonalTasksUseCase(
    private val syncRepository: SyncRepository,
    private val taskDao: TaskDao,
    private val taskCompletionDao: TaskCompletionDao,
    private val prefDatastore: prefDatastore,
    private val tokenAuthenticator: TokenAuthenticator
) {
    suspend fun execute(onError: (String) -> Unit = {}): Result<PersonalSyncDataDTO> {
        return try {
            val sinceSeq = prefDatastore.seq.first()
            Log.d("SyncPersonalTasksUC", "Starting syncPersonalTasks with sinceSeq=$sinceSeq")

            val syncResult = RetryRequest.callWithRetry(authenticator = tokenAuthenticator) {
                syncRepository.syncPersonalTask(sinceSeq)
            }

            syncResult.onSuccess { data ->
                val toBeDeletedTasks = prefDatastore.getToBeDeletedTasks().first()
                val toBeDeletedCompletions = prefDatastore.getToBeDeletedTaskCompletions().first()

                // Process Tasks with Version Conflict Resolution
                data.tasks.forEach { remoteTaskDto ->
                    if (remoteTaskDto.isDeleted) {
                        if (remoteTaskDto.id in toBeDeletedTasks) {
                            prefDatastore.removeToBeDeletedTasks(remoteTaskDto.id)
                        }
                        taskDao.deleteTask(remoteTaskDto.toTaskEntity())
                    } else if (remoteTaskDto.id !in toBeDeletedTasks) {
                        val localTask = taskDao.getTaskById(remoteTaskDto.id)
                        if (localTask == null || remoteTaskDto.version >= localTask.version) {
                            taskDao.upsertTask(remoteTaskDto.toTaskEntity(SYNC_STATE.SYNCED))
                            Log.d("SyncPersonalTasksUC", "Upserted remote task ${remoteTaskDto.id} (remote v${remoteTaskDto.version} >= local v${localTask?.version ?: -1})")
                        } else {
                            Log.d("SyncPersonalTasksUC", "Retained local task ${remoteTaskDto.id} (local v${localTask.version} > remote v${remoteTaskDto.version})")
                        }
                    }
                }

                // Process Task Completions with Version Conflict Resolution
                data.taskCompletions.forEach { remoteCompletionDto ->
                    if (remoteCompletionDto.isDeleted) {
                        if (remoteCompletionDto.id in toBeDeletedCompletions) {
                            prefDatastore.removeToBeDeletedTaskCompletions(remoteCompletionDto.id)
                        }
                        taskCompletionDao.deleteTaskCompletion(remoteCompletionDto.toTaskCompletion())
                    } else if (remoteCompletionDto.id !in toBeDeletedCompletions) {
                        val localCompletion = taskCompletionDao.getTaskCompletionById(remoteCompletionDto.id)
                        if (localCompletion == null || remoteCompletionDto.version >= localCompletion.version) {
                            taskCompletionDao.upsertTaskCompletion(remoteCompletionDto.toTaskCompletion(SYNC_STATE.SYNCED))
                            Log.d("SyncPersonalTasksUC", "Upserted remote completion ${remoteCompletionDto.id} (remote v${remoteCompletionDto.version} >= local v${localCompletion?.version ?: -1})")
                        } else {
                            Log.d("SyncPersonalTasksUC", "Retained local completion ${remoteCompletionDto.id} (local v${localCompletion.version} > remote v${remoteCompletionDto.version})")
                        }
                    }
                }

                // Update max sequence in DataStore
                if (data.maxSeq > sinceSeq) {
                    prefDatastore.saveSeq(data.maxSeq)
                    Log.d("SyncPersonalTasksUC", "Updated DataStore seq to ${data.maxSeq}")
                }
            }.onFailure { error ->
                Log.e("SyncPersonalTasksUC", "Failed to sync personal tasks: ${error.message}", error)
                onError(error.message ?: "Failed to sync personal tasks")
            }

            syncResult
        } catch (e: Exception) {
            Log.e("SyncPersonalTasksUC", "Error executing SyncPersonalTasksUseCase: ${e.message}", e)
            onError(e.message ?: "Error syncing personal tasks")
            Result.failure(e)
        }
    }
}
