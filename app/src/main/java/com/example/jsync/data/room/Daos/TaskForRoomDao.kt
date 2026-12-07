package com.example.jsync.data.room.Daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.jsync.data.room.entities.TaskForRoom
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskForRoomDao {
    @Upsert
    suspend fun upsertTaskForRoom(taskForRoom: TaskForRoom)

    @Delete
    suspend fun deleteTaskForRoom(taskForRoom: TaskForRoom)

    @Query("SELECT * FROM taskForRooms WHERE id = :id LIMIT 1")
    suspend fun getTaskForRoomById(id: String): TaskForRoom?

    @Query("SELECT * FROM taskForRooms WHERE taskRoomId = :taskRoomId AND isDeleted = 0 ORDER BY priority DESC")
    fun getTasksForRoom(taskRoomId: String): Flow<List<TaskForRoom>>

    @Query("SELECT * FROM taskForRooms WHERE taskRoomId = :taskRoomId AND isDeleted = 0 AND belongsToDate BETWEEN :startOfDay AND :endOfDay ORDER BY priority DESC")
    fun getTasksForRoomByDate(taskRoomId: String, startOfDay: Long, endOfDay: Long): Flow<List<TaskForRoom>>

    @Query("SELECT * FROM taskForRooms WHERE syncState != 'SYNCED'")
    suspend fun getPendingTasksForRoom(): List<TaskForRoom>

    @Query("UPDATE taskForRooms SET syncState = 'SYNCED' WHERE id = :id AND version = :expectedVersion")
    suspend fun markSyncedIfUnchanged(id: String, expectedVersion: Long)

    @Query("DELETE FROM taskForRooms WHERE id = :id")
    suspend fun deleteTaskForRoomById(id: String)
}
