package com.example.jsync.data.room.Daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.jsync.data.models.TaskUnreadCount
import com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskForRoomDiscussionMessageDao {
    @Upsert
    suspend fun upsertMessage(message: TaskForRoomDiscussionMessage)

    @Upsert
    suspend fun upsertMessages(messages: List<TaskForRoomDiscussionMessage>)

    @Delete
    suspend fun deleteMessage(message: TaskForRoomDiscussionMessage)

    @Query("SELECT * FROM taskForRoomDiscussionMessages WHERE id = :id LIMIT 1")
    suspend fun getMessageById(id: String): TaskForRoomDiscussionMessage?

    @Query("SELECT * FROM taskForRoomDiscussionMessages WHERE taskForRoomId = :taskForRoomId AND isDeleted = 0 ORDER BY createdAt ASC")
    fun getMessagesForTask(taskForRoomId: String): Flow<List<TaskForRoomDiscussionMessage>>

    @Query("SELECT * FROM taskForRoomDiscussionMessages WHERE taskForRoomId = :taskForRoomId AND isDeleted = 0 ORDER BY createdAt ASC")
    suspend fun getMessagesForTaskSync(taskForRoomId: String): List<TaskForRoomDiscussionMessage>

    @Query("SELECT * FROM taskForRoomDiscussionMessages WHERE syncState != 'SYNCED'")
    suspend fun getPendingMessages(): List<TaskForRoomDiscussionMessage>

    @Query("SELECT taskForRoomId, COUNT(*) AS unreadCount FROM taskForRoomDiscussionMessages WHERE hasRead = 0 AND isDeleted = 0 GROUP BY taskForRoomId")
    fun getUnreadMessageCountsByTask(): Flow<List<TaskUnreadCount>>

    @Query("SELECT COUNT(*) FROM taskForRoomDiscussionMessages WHERE taskForRoomId = :taskForRoomId AND hasRead = 0 AND isDeleted = 0")
    fun getUnreadMessageCountForTask(taskForRoomId: String): Flow<Int>

    @Query("UPDATE taskForRoomDiscussionMessages SET hasRead = 1 WHERE taskForRoomId = :taskForRoomId AND hasRead = 0")
    suspend fun markMessagesAsReadForTask(taskForRoomId: String)

    @Query("UPDATE taskForRoomDiscussionMessages SET hasRead = 1 WHERE id IN (:messageIds)")
    suspend fun markMessagesAsRead(messageIds: List<String>)

    @Query("UPDATE taskForRoomDiscussionMessages SET syncState = 'SYNCED' WHERE id = :id AND version = :expectedVersion")
    suspend fun markSyncedIfUnchanged(id: String, expectedVersion: Long)

    @Query("DELETE FROM taskForRoomDiscussionMessages WHERE taskForRoomId = :taskForRoomId")
    suspend fun deleteMessagesForTask(taskForRoomId: String)
}
