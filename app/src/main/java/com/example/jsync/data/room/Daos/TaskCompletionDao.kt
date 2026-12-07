package com.example.jsync.data.room.Daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.jsync.data.room.entities.TaskCompletion
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskCompletionDao {
    @Upsert
    suspend fun upsertTaskCompletion(taskCompletion: TaskCompletion)

    @Delete
    suspend fun deleteTaskCompletion(taskCompletion: TaskCompletion)

    @Query("SELECT * FROM taskCompletions WHERE id = :id LIMIT 1")
    suspend fun getTaskCompletionById(id: String): TaskCompletion?

    @Query("""
        SELECT taskCompletions.* FROM taskCompletions INNER JOIN tasks ON taskCompletions.taskId = tasks.id
        WHERE tasks.userId = :userId AND
               taskCompletions.completionDate BETWEEN :startDate AND :endDate
    """)
    fun getTaskCompletionOfDate(startDate: Long, endDate: Long, userId: String): Flow<List<TaskCompletion>>

    @Query("""
        SELECT * FROM taskCompletions WHERE syncState != 'SYNCED'
    """)
    suspend fun getPendingTaskCompletions(): List<TaskCompletion>

    @Query(
        """
            UPDATE taskCompletions 
            SET syncState = 'SYNCED' 
            WHERE id = :id AND version = :expectedVersion
        """
    )
    suspend fun markSyncedIfUnchanged(
        id: String,
        expectedVersion: Long
    )

    @Query("SELECT * FROM taskCompletions")
    fun getAllTaskCompletions(): Flow<List<TaskCompletion>>
}
