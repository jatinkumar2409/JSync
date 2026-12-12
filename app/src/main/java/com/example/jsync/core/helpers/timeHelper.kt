package com.example.jsync.core.helpers

import android.os.Build
import androidx.annotation.RequiresApi
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class WeekTimeline(
    val currentDayOfWeek: String,
    val mondayStartMillis: Long,
    val sundayEndMillis: Long
)

object timeHelper {
    @RequiresApi(Build.VERSION_CODES.O)
    fun getCurrentTime(): String {
        val formatter = DateTimeFormatter.ofPattern("HH:mm")
        return Instant.ofEpochMilli(System.currentTimeMillis())
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(formatter)
    }

    fun formatDate(millis: Long): String {
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        formatter.timeZone = TimeZone.getDefault()
        return formatter.format(Date(millis))
    }

    fun formatDay(millis: Long): String {
        val formatter = SimpleDateFormat("EEEE", Locale.getDefault())
        formatter.timeZone = TimeZone.getDefault()
        return formatter.format(Date(millis))
    }

    fun formatTime(timestamp: Long): String {
        val formatter = SimpleDateFormat("hh:mm a", Locale.getDefault())
        formatter.timeZone = TimeZone.getDefault()
        return formatter.format(Date(timestamp))
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun formatTimeStampToTime(timestamp: Long): String {
        val localTime = java.time.Instant.ofEpochMilli(timestamp)
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalTime()

        return java.time.format.DateTimeFormatter.ofPattern("HH : mm")
            .format(localTime)
    }

    fun getStartOfDay(timestamp: Long): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    fun getEndOfDay(timestamp: Long): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return calendar.timeInMillis
    }

    fun getCurrentWeekTimeline(timestamp: Long = System.currentTimeMillis()): WeekTimeline {
        val calendar = Calendar.getInstance(Locale.getDefault()).apply {
            timeInMillis = timestamp
            firstDayOfWeek = Calendar.MONDAY
        }

        val dayFormatter = SimpleDateFormat("EEEE", Locale.getDefault()).apply {
            timeZone = TimeZone.getDefault()
        }
        val currentDayName = dayFormatter.format(Date(timestamp))

        val mondayCal = (calendar.clone() as Calendar).apply {
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val sundayCal = (calendar.clone() as Calendar).apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }

        return WeekTimeline(
            currentDayOfWeek = currentDayName,
            mondayStartMillis = mondayCal.timeInMillis,
            sundayEndMillis = sundayCal.timeInMillis
        )
    }
}
