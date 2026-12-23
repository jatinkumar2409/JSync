package com.example.jsync.core.helpers

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks the currently visible room ID, task ID, and active day's start/end timestamps on screen.
 */
class ActiveRoomTracker {
    private val _currentRoomId = MutableStateFlow<String?>(null)
    val currentRoomId: StateFlow<String?> = _currentRoomId.asStateFlow()

    private val _currentTaskForRoomId = MutableStateFlow<String?>(null)
    val currentTaskForRoomId: StateFlow<String?> = _currentTaskForRoomId.asStateFlow()

    private val _startTime = MutableStateFlow(timeHelper.getStartOfDay(System.currentTimeMillis()))
    val startTime: StateFlow<Long> = _startTime.asStateFlow()

    private val _endTime = MutableStateFlow(timeHelper.getEndOfDay(System.currentTimeMillis()))
    val endTime: StateFlow<Long> = _endTime.asStateFlow()

    fun setCurrentRoomId(roomId: String?) {
        _currentRoomId.value = roomId
        val now = System.currentTimeMillis()
        _startTime.value = timeHelper.getStartOfDay(now)
        _endTime.value = timeHelper.getEndOfDay(now)
    }

    fun setCurrentTaskForRoomId(taskForRoomId: String?) {
        _currentTaskForRoomId.value = taskForRoomId
    }

    fun clearCurrentTaskForRoomId() {
        _currentTaskForRoomId.value = null
    }

    fun setCurrentDate(date: Long) {
        _startTime.value = timeHelper.getStartOfDay(date)
        _endTime.value = timeHelper.getEndOfDay(date)
    }

    fun updateActiveRoom(roomId: String?, date: Long) {
        _currentRoomId.value = roomId
        setCurrentDate(date)
    }

    fun clear() {
        _currentRoomId.value = null
        _currentTaskForRoomId.value = null
        val now = System.currentTimeMillis()
        _startTime.value = timeHelper.getStartOfDay(now)
        _endTime.value = timeHelper.getEndOfDay(now)
    }
}
