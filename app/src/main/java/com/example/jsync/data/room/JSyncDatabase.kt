package com.example.jsync.data.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.jsync.data.room.Daos.TaskAssigneeForRoomDao
import com.example.jsync.data.room.Daos.TaskCompletionDao
import com.example.jsync.data.room.Daos.TaskCompletionForRoomDao
import com.example.jsync.data.room.Daos.TaskDao
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskRoomDao
import com.example.jsync.data.room.converters.SyncConverters
import com.example.jsync.data.room.entities.TaskAssigneeForRoom
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.room.entities.TaskCompletionForRoom
import com.example.jsync.data.room.entities.TaskEntity
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.data.room.entities.TaskRoom

@Database(
    entities = [
        TaskEntity::class,
        TaskCompletion::class,
        TaskRoom::class,
        TaskForRoom::class,
        TaskCompletionForRoom::class,
        TaskAssigneeForRoom::class
    ],
    version = 5
)
@TypeConverters(SyncConverters::class)
abstract class JSyncDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun taskCompletionDao(): TaskCompletionDao
    abstract fun taskRoomDao(): TaskRoomDao
    abstract fun taskForRoomDao(): TaskForRoomDao
    abstract fun taskCompletionForRoomDao(): TaskCompletionForRoomDao
    abstract fun taskAssigneeForRoomDao(): TaskAssigneeForRoomDao
}
