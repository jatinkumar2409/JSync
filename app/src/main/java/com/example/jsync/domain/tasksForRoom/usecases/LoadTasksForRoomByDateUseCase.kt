package com.example.jsync.domain.tasksForRoom.usecases

import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.models.TaskForRoomWithUnreadMessages
import com.example.jsync.data.room.Daos.TaskForRoomDao
import com.example.jsync.data.room.Daos.TaskForRoomDiscussionMessageDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class LoadTasksForRoomByDateUseCase(
    private val taskForRoomDao: TaskForRoomDao,
    private val taskForRoomDiscussionMessageDao: TaskForRoomDiscussionMessageDao
) {
    fun execute(taskRoomId: String, belongsToDate: Long): Flow<List<TaskForRoomWithUnreadMessages>> {
        val startOfDay = timeHelper.getStartOfDay(belongsToDate)
        val endOfDay = timeHelper.getEndOfDay(belongsToDate)
        return combine(
            taskForRoomDao.getTasksForRoomByDate(taskRoomId, startOfDay, endOfDay),
            taskForRoomDiscussionMessageDao.getUnreadMessageCountsByTask()
        ) { tasks, unreadCounts ->
            val unreadMap = unreadCounts.associate { it.taskForRoomId to it.unreadCount }
            tasks.map { task ->
                TaskForRoomWithUnreadMessages(
                    task = task,
                    unreadMessagesCount = unreadMap[task.id] ?: 0
                )
            }
        }
    }
}
