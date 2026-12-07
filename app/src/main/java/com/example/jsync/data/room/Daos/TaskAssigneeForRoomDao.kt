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

    @Query("SELECT * FROM taskForRoomAssignees WHERE id = :id LIMIT 1")
    suspend fun getAssigneeById(id: String): TaskAssigneeForRoom?

    @Query("SELECT * FROM taskForRoomAssignees WHERE taskForRoomId = :taskForRoomId")
    fun getAssigneesForTask(taskForRoomId: String): Flow<List<TaskAssigneeForRoom>>

    @Query("SELECT * FROM taskForRoomAssignees WHERE syncState != 'SYNCED'")
    suspend fun getPendingAssigneesForRoom(): List<TaskAssigneeForRoom>

    @Query("UPDATE taskForRoomAssignees SET syncState = 'SYNCED' WHERE id = :id AND version = :expectedVersion")
    suspend fun markSyncedIfUnchanged(id: String, expectedVersion: Long)

    @Query("DELETE FROM taskForRoomAssignees WHERE id = :id")
    suspend fun deleteAssigneeById(id: String)
}
