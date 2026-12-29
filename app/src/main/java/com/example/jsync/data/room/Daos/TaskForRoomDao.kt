package com.example.jsync.data.room.Daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.jsync.data.models.RoomUnreadCount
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

    @Query("""
        SELECT * FROM taskForRooms
        WHERE taskRoomId = :taskRoomId
          AND isDeleted = 0
          AND (
              (type = 1 AND belongsToDate BETWEEN :startOfDay AND :endOfDay)
              OR (type = 0 AND belongsToDate BETWEEN :startOfDay AND :endOfDay AND expiryTime IS NOT NULL AND :currentTime < expiryTime)
              OR (type = 2 AND belongsToDate <= :endOfDay)
              OR (type = 3 AND belongsToDate <= :endOfDay)
          )
        ORDER BY priority DESC
    """)
    fun getTasksForRoomByDate(
        taskRoomId: String,
        startOfDay: Long,
        endOfDay: Long,
        currentTime: Long = System.currentTimeMillis()
    ): Flow<List<TaskForRoom>>

    @Query("SELECT * FROM taskForRooms WHERE syncState != 'SYNCED'")
    suspend fun getPendingTasksForRoom(): List<TaskForRoom>

    @Query("UPDATE taskForRooms SET syncState = 'SYNCED' WHERE id = :id AND version = :expectedVersion")
    suspend fun markSyncedIfUnchanged(id: String, expectedVersion: Long)

    @Query("SELECT taskRoomId, COUNT(*) AS unreadCount FROM taskForRooms WHERE hasRead = 0 AND isDeleted = 0 GROUP BY taskRoomId")
    fun getUnreadTaskCountsByRoom(): Flow<List<RoomUnreadCount>>

    @Query("UPDATE taskForRooms SET hasRead = 1 WHERE id IN (:taskIds)")
    suspend fun markTasksAsRead(taskIds: List<String>)

    @Query("UPDATE taskForRooms SET hasRead = 1 WHERE taskRoomId = :taskRoomId AND hasRead = 0 AND belongsToDate BETWEEN :startOfDay AND :endOfDay")
    suspend fun markTasksAsReadForRoomByDate(taskRoomId: String, startOfDay: Long, endOfDay: Long)

    @Query(
        """
        SELECT DISTINCT belongsToDate
        FROM taskForRooms
        WHERE taskRoomId = :taskRoomId
          AND hasRead = 0
          AND isDeleted = 0
        """
    )
    fun getUnreadTaskDatesForRoom(taskRoomId: String): Flow<List<Long>>

    @Query(
        """
        SELECT DISTINCT t.belongsToDate
        FROM taskForRooms t
        INNER JOIN taskForRoomAssignees a
            ON t.id = a.taskForRoomId
            AND t.taskRoomId = a.taskRoomId
        WHERE t.taskRoomId = :taskRoomId
          AND a.assigneeId = :userId
          AND t.isDeleted = 0
          AND a.syncState != 'TO_BE_DELETED'
        """
    )
    fun getAssignedTaskDatesForRoom(taskRoomId: String, userId: String): Flow<List<Long>>

    @Query("DELETE FROM taskForRooms WHERE id = :id")
    suspend fun deleteTaskForRoomById(id: String)
}
