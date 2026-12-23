package com.example.jsync.core.helpers.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.jsync.ui.theme.blue40
import com.example.jsync.ui.theme.blue80
import com.kizitonwose.calendar.compose.HorizontalCalendar
import com.kizitonwose.calendar.compose.rememberCalendarState
import com.kizitonwose.calendar.core.CalendarDay
import com.kizitonwose.calendar.core.DayPosition
import com.kizitonwose.calendar.core.daysOfWeek
import com.kizitonwose.calendar.core.firstDayOfWeekFromLocale
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun JSyncUnreadCalendarDialog(
    selectedDate: LocalDate = LocalDate.now(),
    datesWithUnreadUpdates: Set<LocalDate> = emptySet(),
    datesWithTasksAssigned: Set<LocalDate> = emptySet(),
    onDismiss: () -> Unit = {},
    onDateClick: (LocalDate) -> Unit = {}
) {
    Dialog(onDismissRequest = onDismiss) {
        JSyncUnreadCalendarContent(
            selectedDate = selectedDate,
            datesWithUnreadUpdates = datesWithUnreadUpdates,
            datesWithTasksAssigned = datesWithTasksAssigned,
            onDismiss = onDismiss,
            onDateClick = onDateClick
        )
    }
}

@Composable
private fun JSyncUnreadCalendarContent(
    selectedDate: LocalDate,
    datesWithUnreadUpdates: Set<LocalDate>,
    datesWithTasksAssigned: Set<LocalDate>,
    onDismiss: () -> Unit,
    onDateClick: (LocalDate) -> Unit
) {
    val currentMonth = remember(selectedDate) { YearMonth.from(selectedDate) }
    val startMonth = remember(currentMonth) { currentMonth.minusMonths(24) }
    val endMonth = remember(currentMonth) { currentMonth.plusMonths(12) }
    val firstDayOfWeek = remember { firstDayOfWeekFromLocale() }
    val daysOfWeek = remember(firstDayOfWeek) { daysOfWeek(firstDayOfWeek) }
    val coroutineScope = rememberCoroutineScope()

    val calendarState = rememberCalendarState(
        startMonth = startMonth,
        endMonth = endMonth,
        firstVisibleMonth = currentMonth,
        firstDayOfWeek = firstDayOfWeek
    )

    val visibleMonth = calendarState.firstVisibleMonth.yearMonth
    val today = remember { LocalDate.now() }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Month & Year Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            calendarState.animateScrollToMonth(visibleMonth.minusMonths(1))
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Month",
                        tint = blue80
                    )
                }

                Text(
                    text = "${visibleMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${visibleMonth.year}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = blue80
                )

                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            calendarState.animateScrollToMonth(visibleMonth.plusMonths(1))
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Month",
                        tint = blue80
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Weekday Headers
            Row(modifier = Modifier.fillMaxWidth()) {
                daysOfWeek.forEach { dayOfWeek ->
                    Text(
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        text = dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = blue40
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Calendar Grid
            HorizontalCalendar(
                state = calendarState,
                dayContent = { day ->
                    CalendarDayCell(
                        day = day,
                        isSelected = day.position == DayPosition.MonthDate && day.date == selectedDate,
                        isToday = day.position == DayPosition.MonthDate && day.date == today,
                        hasUnread = day.position == DayPosition.MonthDate && day.date in datesWithUnreadUpdates,
                        hasAssignedTasks = day.position == DayPosition.MonthDate && day.date in datesWithTasksAssigned,
                        onClick = {
                            if (day.position == DayPosition.MonthDate) {
                                onDateClick(day.date)
                            }
                        }
                    )
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(text = "Close", color = blue80)
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: CalendarDay,
    isSelected: Boolean,
    isToday: Boolean,
    hasUnread: Boolean,
    hasAssignedTasks: Boolean,
    onClick: () -> Unit
) {
    val isInMonth = day.position == DayPosition.MonthDate

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(CircleShape)
            .then(
                if (isSelected) {
                    Modifier.background(blue40)
                } else if (isToday) {
                    Modifier.border(width = 1.5.dp, color = blue40, shape = CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(enabled = isInMonth, onClick = onClick)
            .alpha(if (isInMonth) 1f else 0.3f),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = day.date.dayOfMonth.toString(),
                fontSize = 14.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isSelected -> Color.White
                    isToday -> blue80
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.height(5.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasUnread) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFBC02D))
                    )
                }
                if (hasAssignedTasks) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Color.White else blue80)
                    )
                }
            }
        }
    }
}

@Preview(name = "Unread Calendar Dialog", showBackground = true)
@Composable
private fun JSyncUnreadCalendarDialogPreview() {
    val today = LocalDate.of(2026, 12, 22)
    JSyncUnreadCalendarContent(
        selectedDate = today,
        datesWithUnreadUpdates = setOf(
            LocalDate.of(2026, 12, 5),
            LocalDate.of(2026, 12, 14),
            LocalDate.of(2026, 12, 22),
            LocalDate.of(2026, 12, 28)
        ),
        datesWithTasksAssigned = setOf(
            LocalDate.of(2026, 12, 8),
            LocalDate.of(2026, 12, 14),
            LocalDate.of(2026, 12, 22),
            LocalDate.of(2026, 12, 25)
        ),
        onDismiss = {},
        onDateClick = {}
    )
}
