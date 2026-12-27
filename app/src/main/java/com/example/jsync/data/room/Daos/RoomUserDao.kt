package com.example.jsync.data.room.Daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.jsync.data.room.entities.RoomUser
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomUserDao {
    @Upsert
    suspend fun upsertUser(user: RoomUser)

    @Upsert
    suspend fun upsertUsers(users: List<RoomUser>)

    @Delete
    suspend fun deleteUser(user: RoomUser)

    @Query("SELECT * FROM roomUsers WHERE userId = :userId LIMIT 1")
    suspend fun getUserById(userId: String): RoomUser?

    @Query("SELECT * FROM roomUsers WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): RoomUser?

    @Query("SELECT * FROM roomUsers WHERE userId IN (:userIds)")
    fun getUsersByIds(userIds: List<String>): Flow<List<RoomUser>>

    @Query("SELECT * FROM roomUsers WHERE userId IN (:userIds)")
    suspend fun getUsersByIdsList(userIds: List<String>): List<RoomUser>

    @Query("DELETE FROM roomUsers WHERE userId = :userId")
    suspend fun deleteUserById(userId: String)

    @Query("UPDATE roomUsers SET profile = :profileUrl WHERE userId = :userId")
    suspend fun updateUserProfile(userId: String, profileUrl: String)

    @Query("UPDATE roomUsers SET name = :name WHERE userId = :userId")
    suspend fun updateUserName(userId: String, name: String)
}
