package com.example.jsync.data.room.Daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskCompletionForRoomDao {
    @Upsert
    suspend fun upsertTaskCompletionForRoom(taskCompletionForRoom: TaskCompletionForRoom)

    @Delete
    suspend fun deleteTaskCompletionForRoom(taskCompletionForRoom: TaskCompletionForRoom)

    @Query("SELECT * FROM taskCompletionForRooms WHERE taskForRoomId = :taskForRoomId LIMIT 1")
    suspend fun getTaskCompletionForRoomById(taskForRoomId: String): TaskCompletionForRoom?

    @Query("""
        SELECT taskCompletionForRooms.* FROM taskCompletionForRooms 
        INNER JOIN taskForRooms ON taskCompletionForRooms.taskForRoomId = taskForRooms.id
        WHERE taskForRooms.taskRoomId = :taskRoomId AND taskCompletionForRooms.isDeleted = 0
    """)
    fun getTaskCompletionsForRoom(taskRoomId: String): Flow<List<TaskCompletionForRoom>>

    @Query("""
        SELECT taskCompletionForRooms.* FROM taskCompletionForRooms 
        INNER JOIN taskForRooms ON taskCompletionForRooms.taskForRoomId = taskForRooms.id
        WHERE taskForRooms.taskRoomId = :taskRoomId AND taskCompletionForRooms.isDeleted = 0 
        AND taskCompletionForRooms.completionDate BETWEEN :startOfDay AND :endOfDay
    """)
    fun getTaskCompletionsForRoomByDate(taskRoomId: String, startOfDay: Long, endOfDay: Long): Flow<List<TaskCompletionForRoom>>

    @Query("SELECT * FROM taskCompletionForRooms WHERE syncState != 'SYNCED'")
    suspend fun getPendingTaskCompletionsForRoom(): List<TaskCompletionForRoom>

    @Query("UPDATE taskCompletionForRooms SET syncState = 'SYNCED' WHERE taskForRoomId = :taskForRoomId AND version = :expectedVersion")
    suspend fun markSyncedIfUnchanged(taskForRoomId: String, expectedVersion: Long)

    @Query("DELETE FROM taskCompletionForRooms WHERE taskForRoomId = :taskForRoomId")
    suspend fun deleteTaskCompletionForRoomById(taskForRoomId: String)
}
