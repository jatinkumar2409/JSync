package com.example.jsync.data.room.Daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.jsync.data.room.entities.TaskRoomMember
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskRoomMemberDao {
    @Upsert
    suspend fun upsertMember(member: TaskRoomMember)

    @Upsert
    suspend fun upsertMembers(members: List<TaskRoomMember>)

    @Delete
    suspend fun deleteMember(member: TaskRoomMember)

    @Query("SELECT * FROM taskRoomMembers WHERE memberId = :memberId AND taskRoomId = :taskRoomId LIMIT 1")
    suspend fun getMember(memberId: String, taskRoomId: String): TaskRoomMember?

    @Query("SELECT * FROM taskRoomMembers WHERE taskRoomId = :taskRoomId AND removedOn IS NULL")
    fun getMembersForRoom(taskRoomId: String): Flow<List<TaskRoomMember>>

    @Query("SELECT * FROM taskRoomMembers WHERE syncState != 'SYNCED'")
    suspend fun getPendingMembers(): List<TaskRoomMember>

    @Query("UPDATE taskRoomMembers SET syncState = 'SYNCED' WHERE memberId = :memberId AND taskRoomId = :taskRoomId AND version = :expectedVersion")
    suspend fun markSyncedIfUnchanged(memberId: String, taskRoomId: String, expectedVersion: Long)

    @Query("SELECT taskRoomId FROM taskRoomMembers WHERE memberId = :memberId AND removedOn IS NULL")
    fun getActiveRoomIdsForMember(memberId: String): Flow<List<String>>

    @Query("DELETE FROM taskRoomMembers WHERE memberId = :memberId AND taskRoomId = :taskRoomId")
    suspend fun deleteMemberByIds(memberId: String, taskRoomId: String)
}
