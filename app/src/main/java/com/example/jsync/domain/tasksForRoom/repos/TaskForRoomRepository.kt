package com.example.jsync.domain.tasksForRoom.repos

import com.example.jsync.data.models.CreateTaskForRoomDTO
import com.example.jsync.data.models.TaskForRoomAssigneeDTO
import com.example.jsync.data.models.TaskForRoomDTO
import com.example.jsync.data.models.TaskRoomDTO
import com.example.jsync.data.models.TaskRoomMemberDTO

interface TaskForRoomRepository {
    suspend fun addTaskForRoom(createTaskForRoomDTO: CreateTaskForRoomDTO): Result<Boolean>
    suspend fun updateTaskForRoom(taskForRoomDTO: TaskForRoomDTO): Result<Boolean>
    suspend fun deleteTaskForRoom(roomId: String, taskForRoomId: String, version: Long): Result<Boolean>
    suspend fun getTasksForRoom(roomId: String): Result<List<TaskForRoomDTO>>
    suspend fun loadTasksForRoomByDate(roomId: String, startOfDay: Long, endOfDay: Long): Result<List<TaskForRoomDTO>>

    suspend fun assignUserToTask(assignmentDTO: TaskForRoomAssigneeDTO): Result<Boolean>
    suspend fun removeTaskAssignment(roomId: String, taskForRoomId: String, assigneeId: String): Result<Boolean>

    suspend fun updateTaskRoom(taskRoomDTO: TaskRoomDTO): Result<Boolean>
    suspend fun removeTaskRoom(taskRoomId: String, version: Long): Result<Boolean>
    suspend fun addTaskRoomMember(memberDTO: TaskRoomMemberDTO): Result<Boolean>
    suspend fun removeTaskRoomMember(memberId: String, taskRoomId: String, version: Long): Result<Boolean>
}
