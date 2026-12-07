package com.example.jsync.data.room.Daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.jsync.data.room.entities.TaskRoom
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskRoomDao {
    @Upsert
    suspend fun upsertTaskRoom(taskRoom: TaskRoom)

    @Delete
    suspend fun deleteTaskRoom(taskRoom: TaskRoom)

    @Query("SELECT * FROM taskRooms WHERE id = :id LIMIT 1")
    suspend fun getTaskRoomById(id: String): TaskRoom?

    @Query("SELECT * FROM taskRooms WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun getAllJoinedRooms(): Flow<List<TaskRoom>>

    @Query("DELETE FROM taskRooms WHERE id = :id")
    suspend fun deleteTaskRoomById(id: String)
}
