package com.example.jsync.domain.tasksForRoom.usecases

import com.example.jsync.data.room.Daos.TaskForRoomDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class RoomCalendarDates(
    val unreadDates: Set<LocalDate> = emptySet(),
    val assignedDates: Set<LocalDate> = emptySet()
)

class GetRoomCalendarDatesUseCase(
    private val taskForRoomDao: TaskForRoomDao
) {
    fun execute(taskRoomId: String, userId: String): Flow<RoomCalendarDates> {
        return combine(
            taskForRoomDao.getUnreadTaskDatesForRoom(taskRoomId),
            taskForRoomDao.getAssignedTaskDatesForRoom(taskRoomId, userId)
        ) { unreadMillis, assignedMillis ->
            val zone = ZoneId.systemDefault()
            RoomCalendarDates(
                unreadDates = unreadMillis.map { millis ->
                    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
                }.toSet(),
                assignedDates = assignedMillis.map { millis ->
                    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
                }.toSet()
            )
        }
    }
}
