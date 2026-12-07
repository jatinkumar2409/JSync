package com.example.jsync.presentation.rooms.roomTasks

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.helpers.toTaskForRoomDto
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.ui.theme.blue80
import org.koin.androidx.compose.koinViewModel
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomTasksScreen(
    roomId: String,
    viewModel: RoomTasksViewModel = koinViewModel(),
    tasksForRoomViewModel: TasksForRoomViewModel = koinViewModel(),
    taskCompletionsForRoomViewModel: TaskCompletionsForRoomViewModel = koinViewModel(),
    onBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(roomId) {
        viewModel.setRoomId(roomId)
    }

    val daysOfWeek = (0..6).map { dayOffset ->
        uiState.weekTimeline.mondayStartMillis + TimeUnit.DAYS.toMillis(dayOffset.toLong())
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Room Tasks",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = blue80,
                    titleContentColor = if (isSystemInDarkTheme()) Color.White else Color.Black,
                    actionIconContentColor = if (isSystemInDarkTheme()) Color.White else Color.Black
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { /* Add task modal trigger */ },
                containerColor = blue80,
                contentColor = Color.White
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Task for Room"
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val activeIndex = daysOfWeek.indexOfFirst {
                timeHelper.getStartOfDay(it) == timeHelper.getStartOfDay(uiState.selectedDayMillis)
            }.let { if (it == -1) 0 else it }

            ScrollableTabRow(
                selectedTabIndex = activeIndex,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = blue80,
                edgePadding = 12.dp
            ) {
                daysOfWeek.forEachIndexed { index, dayMillis ->
                    val dayName = timeHelper.formatDay(dayMillis).take(3)
                    val isSelected = index == activeIndex
                    Tab(
                        selected = isSelected,
                        onClick = { viewModel.selectDate(dayMillis) },
                        text = {
                            Text(
                                text = dayName,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            if (uiState.tasksForDay.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "No Tasks for ${timeHelper.formatDay(uiState.selectedDayMillis)}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = timeHelper.formatDate(uiState.selectedDayMillis),
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.tasksForDay, key = { it.id }) { task ->
                        val isCompleted = uiState.completionsForDay.any { it.taskForRoomId == task.id }
                        RoomTaskItemCard(
                            task = task,
                            isCompleted = isCompleted,
                            onToggleDone = { done ->
                                if (done) {
                                    taskCompletionsForRoomViewModel.addTaskCompletionForRoom(
                                        taskForRoomDTO = task.toTaskForRoomDto(),
                                        userId = task.creatorId
                                    )
                                } else {
                                    val completion = uiState.completionsForDay.firstOrNull { it.taskForRoomId == task.id }
                                    if (completion != null) {
                                        taskCompletionsForRoomViewModel.deleteTaskCompletionForRoom(completion)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomTaskItemCard(
    task: TaskForRoom,
    isCompleted: Boolean,
    onToggleDone: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = { onToggleDone(!isCompleted) }) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Toggle Complete",
                        tint = if (isCompleted) blue80 else Color.Gray
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = task.taskName.ifBlank { "Untitled Task" },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (task.tags.isNotBlank()) {
                        Text(
                            text = task.tags,
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
    }
}
