package com.example.jsync.data.room.Daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.jsync.data.room.entities.TaskRoomSettings
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskRoomSettingsDao {
    @Upsert
    suspend fun upsertSettings(settings: TaskRoomSettings)

    @Delete
    suspend fun deleteSettings(settings: TaskRoomSettings)

    @Query("SELECT * FROM taskRoomSettings WHERE taskRoomId = :taskRoomId LIMIT 1")
    suspend fun getSettingsForRoom(taskRoomId: String): TaskRoomSettings?

    @Query("SELECT * FROM taskRoomSettings WHERE taskRoomId = :taskRoomId LIMIT 1")
    fun observeSettingsForRoom(taskRoomId: String): Flow<TaskRoomSettings?>

    @Query("DELETE FROM taskRoomSettings WHERE taskRoomId = :taskRoomId")
    suspend fun deleteSettingsByRoomId(taskRoomId: String)
}
