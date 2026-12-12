package com.example.jsync.domain.tasksForRoom.repos

import com.example.jsync.data.models.TaskCompletionForRoomDTO

interface TaskCompletionForRoomRepository {
    suspend fun addTaskCompletionForRoom(taskCompletionForRoomDTO: TaskCompletionForRoomDTO): Result<Boolean>
    suspend fun deleteTaskCompletionForRoom(taskForRoomId: String, version: Long): Result<Boolean>
    suspend fun loadTaskCompletionsForRoom(roomId: String, startOfDay: Long, endOfDay: Long): Result<List<TaskCompletionForRoomDTO>>
}
