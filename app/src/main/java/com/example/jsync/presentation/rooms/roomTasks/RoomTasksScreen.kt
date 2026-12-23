package com.example.jsync.presentation.rooms.roomTasks

import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.helpers.ui.BinaryDialog
import com.example.jsync.core.helpers.ui.JSyncUnreadCalendarDialog
import com.example.jsync.core.helpers.ui.SwipeToRevealItem
import com.example.jsync.data.models.TaskForUi
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoom
import com.example.jsync.ui.theme.blue20
import com.example.jsync.ui.theme.blue40
import com.example.jsync.ui.theme.blue80
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomTasksScreen(
    roomId: String,
    viewModel: RoomTasksViewModel = koinViewModel(),
    onBack: () -> Unit = {},
    onRoomInfoClicked: (String) -> Unit = {},
    onAddTaskClicked: (String) -> Unit = {},
    onAskAiClicked: (String) -> Unit = {},
    onEditTaskClicked: (String, String) -> Unit = { _, _ -> },
    onTaskClicked: (String, String) -> Unit = { _, _ -> },
    onSettingsClicked: () -> Unit = {},
    onAboutClicked: () -> Unit = {}
) {
    val tasks by viewModel.tasksOfDate.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val completions by viewModel.completionsForSelectedDay.collectAsStateWithLifecycle()
    val calendarDates by viewModel.calendarDates.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var searchTodos by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showCalendarDialog by remember { mutableStateOf(false) }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFailedDeleteDialog by remember { mutableStateOf(false) }
    var currentTask by remember { mutableStateOf<TaskForRoom?>(null) }

    val selTags = viewModel.selectedTags

    BackHandler {
        viewModel.clearActiveRoom()
        onBack()
    }

    LaunchedEffect(roomId) {
        viewModel.setRoomId(roomId)
    }

    LaunchedEffect(roomId, selectedDate) {
        viewModel.markTasksAsReadForDate(roomId, selectedDate)
    }

    LaunchedEffect(Unit) {
        viewModel.errorFlow.collect { error ->
            Log.e("RoomTasksScreen", "RoomTasksViewModel error: $error")
            Toast.makeText(context, "Error: $error", Toast.LENGTH_SHORT).show()
        }
    }

    val filteredTasks by remember {
        derivedStateOf {
            var result = tasks

            if (searchTodos.isNotBlank()) {
                result = result.filter { it.taskName.contains(searchTodos, ignoreCase = true) }
            }

            if ("Undone" in selTags) {
                result = result.filter { !it.hasDone }
            }

            val actualTags = selTags - "Undone"
            if (actualTags.isNotEmpty()) {
                result = result.filter { task ->
                    task.tags.split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .any { it in actualTags }
                }
            }

            result
        }
    }

    if (showCalendarDialog) {
        val selectedLocalDate = remember(selectedDate) {
            Instant.ofEpochMilli(selectedDate)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
        }
        JSyncUnreadCalendarDialog(
            selectedDate = selectedLocalDate,
            datesWithUnreadUpdates = calendarDates.unreadDates,
            datesWithTasksAssigned = calendarDates.assignedDates,
            onDismiss = { showCalendarDialog = false },
            onDateClick = { clickedDate ->
                val dateMillis = clickedDate
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                viewModel.selectDate(dateMillis)
                showCalendarDialog = false
            }
        )
    }

    if (showDeleteDialog && currentTask != null) {
        BinaryDialog(
            mainText = "Are you sure you want to delete this room task?",
            firstButtonText = "Cancel",
            secondButtonText = "Delete",
            onFirstClick = {
                showDeleteDialog = false
                currentTask = null
            },
            onSecondClick = {
                currentTask?.let { viewModel.deleteTask(it) }
                showDeleteDialog = false
                currentTask = null
            }
        )
    }

    if (showFailedDeleteDialog && currentTask != null) {
        BinaryDialog(
            mainText = "Failed to delete room task",
            firstButtonText = "Keep it",
            secondButtonText = "Delete for me",
            onFirstClick = {
                currentTask?.let { viewModel.deleteTaskLocally(it.copy(syncState = SYNC_STATE.SYNCED)) }
                showFailedDeleteDialog = false
                currentTask = null
            },
            onSecondClick = {
                currentTask?.let { viewModel.deleteTaskLocally(it) }
                showFailedDeleteDialog = false
                currentTask = null
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = timeHelper.formatDay(selectedDate),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = timeHelper.formatDate(selectedDate),
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.clearActiveRoom()
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showCalendarDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = "Calendar"
                        )
                    }
                    IconButton(onClick = { onRoomInfoClicked(roomId) }) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Room Info"
                        )
                    }
                    IconButton(onClick = { menuExpanded = !menuExpanded }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More"
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Settings") },
                            onClick = {
                                menuExpanded = false
                                onSettingsClicked()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("About") },
                            onClick = {
                                menuExpanded = false
                                onAboutClicked()
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FloatingActionButton(
                    onClick = { onAskAiClicked(roomId) },
                    containerColor = blue40,
                    contentColor = Color.White
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Ask AI Agent"
                    )
                }
                FloatingActionButton(
                    onClick = { onAddTaskClicked(roomId) },
                    containerColor = blue80,
                    contentColor = Color.White
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Room Task"
                    )
                }
            }
        }
    ) { paddingValues ->
        PullToRefreshBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            isRefreshing = false,
            onRefresh = {
                if (networkStatus) {
                    viewModel.loadRoomTasksFromServer()
                } else {
                    Toast.makeText(context, "Connect to internet to refresh", Toast.LENGTH_SHORT).show()
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                // Animated Search Bar Row
                val buttonWeight by animateFloatAsState(
                    targetValue = if (expanded) 0.2f else 1f,
                    label = "buttonWeight"
                )
                val textFieldWeight by animateFloatAsState(
                    targetValue = if (expanded) 0.8f else 0.0001f,
                    label = "textFieldWeight"
                )
                val textFieldAlpha by animateFloatAsState(
                    targetValue = if (expanded) 1f else 0f,
                    label = "alpha"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchTodos,
                        onValueChange = { searchTodos = it },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(textFieldWeight)
                            .alpha(textFieldAlpha),
                        singleLine = true,
                        placeholder = { Text("Search room tasks...") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = blue40,
                            unfocusedIndicatorColor = blue20
                        )
                    )

                    Button(
                        onClick = { expanded = !expanded },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(buttonWeight)
                            .fillMaxHeight()
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(blue20, blue40, blue80)
                                ),
                                shape = CircleShape
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                            AnimatedVisibility(visible = !expanded) {
                                Text(
                                    text = "Search",
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Tags Filter Row
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items = viewModel.tags) { tag ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                            border = if (tag in selTags) {
                                BorderStroke(
                                    width = 2.dp,
                                    color = if (isSystemInDarkTheme()) Color.White else Color.Black
                                )
                            } else null
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(
                                        brush = Brush.linearGradient(
                                            listOf(blue20, blue40, blue80)
                                        )
                                    )
                                    .clickable {
                                        if (tag in selTags) selTags.remove(tag)
                                        else selTags.add(tag)
                                    }
                            ) {
                                Text(
                                    text = tag,
                                    modifier = Modifier.padding(6.dp),
                                    fontSize = 13.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Tasks List
                if (filteredTasks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No Tasks for ${timeHelper.formatDay(selectedDate)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(items = filteredTasks, key = { it.id }) { task ->
                            val rawTask = viewModel.getRawRoomTaskById(task.id)
                            SwipeToRevealItem(
                                taskForUI = task,
                                onFailedDeleteWarningClicked = {
                                    if (rawTask != null) {
                                        currentTask = rawTask
                                        showFailedDeleteDialog = true
                                    }
                                },
                                onDelete = {
                                    if (rawTask != null) {
                                        currentTask = rawTask
                                        showDeleteDialog = true
                                    }
                                },
                                onEdit = {
                                    onEditTaskClicked(roomId, task.id)
                                },
                                onClick = {
                                    onTaskClicked(roomId, task.id)
                                },
                                onSyncClicked = {
                                    if (networkStatus && rawTask != null) {
                                        val completion = completions.firstOrNull { it.taskForRoomId == task.id }
                                        viewModel.retrySync(rawTask, completion)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Connect to internet to sync this task",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                onDoneToggle = { isDone ->
                                    if (rawTask != null) {
                                        viewModel.toggleTaskCompletion(rawTask, isDone)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
