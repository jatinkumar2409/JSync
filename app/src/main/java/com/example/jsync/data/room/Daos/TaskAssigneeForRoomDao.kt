package com.example.jsync.data.room.Daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskAssigneeForRoomDao {
    @Upsert
    suspend fun upsertAssignee(assignee: TaskAssigneeForRoom)

    @Delete
    suspend fun deleteAssignee(assignee: TaskAssigneeForRoom)

    @Query("SELECT * FROM taskForRoomAssignees WHERE taskRoomId = :taskRoomId AND taskForRoomId = :taskForRoomId AND assigneeId = :assigneeId LIMIT 1")
    suspend fun getAssignee(taskRoomId: String, taskForRoomId: String, assigneeId: String): TaskAssigneeForRoom?

    @Query("SELECT * FROM taskForRoomAssignees WHERE taskForRoomId = :taskForRoomId")
    fun getAssigneesForTask(taskForRoomId: String): Flow<List<TaskAssigneeForRoom>>

    @Query("SELECT * FROM taskForRoomAssignees WHERE taskForRoomId = :taskForRoomId")
    suspend fun getAssigneesForTaskSync(taskForRoomId: String): List<TaskAssigneeForRoom>

    @Query("SELECT * FROM taskForRoomAssignees WHERE syncState != 'SYNCED'")
    suspend fun getPendingAssigneesForRoom(): List<TaskAssigneeForRoom>

    @Query("UPDATE taskForRoomAssignees SET syncState = 'SYNCED' WHERE taskRoomId = :taskRoomId AND taskForRoomId = :taskForRoomId AND assigneeId = :assigneeId AND version = :expectedVersion")
    suspend fun markSyncedIfUnchanged(taskRoomId: String, taskForRoomId: String, assigneeId: String, expectedVersion: Long)

    @Query("SELECT taskForRoomId FROM taskForRoomAssignees WHERE taskRoomId = :taskRoomId AND assigneeId = :userId AND syncState != 'TO_BE_DELETED'")
    fun getAssignedTaskIdsForUserInRoom(taskRoomId: String, userId: String): Flow<List<String>>

    @Query("DELETE FROM taskForRoomAssignees WHERE taskRoomId = :taskRoomId AND taskForRoomId = :taskForRoomId AND assigneeId = :assigneeId")
    suspend fun deleteAssigneeByIds(taskRoomId: String, taskForRoomId: String, assigneeId: String)
}
