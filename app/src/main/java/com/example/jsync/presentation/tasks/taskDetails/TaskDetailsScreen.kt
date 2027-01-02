package com.example.jsync.presentation.tasks.taskDetails

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.helpers.ui.BinaryDialog
import com.example.jsync.core.helpers.ui.DiscussionMessageCard
import com.example.jsync.core.helpers.ui.LoadingScreen
import com.example.jsync.data.models.TaskForUi
import com.example.jsync.data.room.entities.RoomUser
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage
import com.example.jsync.ui.theme.TaskColor
import org.koin.androidx.compose.koinViewModel

@Composable
fun TaskDetailsScreen(
    taskId: String,
    roomId: String? = null,
    viewModel: TaskDetailsViewModel = koinViewModel(),
    discussionViewModel: TaskDiscussionViewModel = koinViewModel(),
    onBack: () -> Unit = {},
    onEditClicked: (String, String?) -> Unit = { _, _ -> }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val discussionState by discussionViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val navigateBack: () -> Unit = {
        viewModel.clearCurrentTaskId()
        onBack()
    }

    BackHandler(onBack = navigateBack)

    LaunchedEffect(taskId, roomId) {
        viewModel.loadTaskDetails(taskId, roomId)
        if (!roomId.isNullOrBlank()) {
            viewModel.markDiscussionMessagesAsRead(taskId)
            discussionViewModel.initialize(taskId)
        }
    }

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) {
            Toast.makeText(context, "Task deleted", Toast.LENGTH_SHORT).show()
            navigateBack()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.errorFlow.collect { error ->
            Toast.makeText(context, "Error: $error", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        discussionViewModel.errorFlow.collect { error ->
            Toast.makeText(context, "Discussion error: $error", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        discussionViewModel.messageFlow.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    TaskDetailsScreenContent(
        uiState = uiState,
        discussionState = discussionState,
        onBack = navigateBack,
        onToggleCompletion = { viewModel.toggleCompletion() },
        onEditClicked = onEditClicked,
        onDeleteClicked = { viewModel.deleteTask() },
        onSendMessage = { discussionViewModel.sendMessage() },
        onUpdateInputText = { discussionViewModel.updateInputText(it) },
        onCancelEditing = { discussionViewModel.cancelEditing() },
        onRetryDiscussionMessage = { discussionViewModel.retryDiscussionMessage(it) },
        onStartEditingMessage = { discussionViewModel.startEditingMessage(it) },
        onDeleteDiscussionMessage = { discussionViewModel.deleteDiscussionMessage(it) },
        onReportDiscussionMessage = { msg ->
            discussionViewModel.reportDiscussionMessage(msg)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailsScreenContent(
    uiState: TaskDetailsUiState,
    discussionState: TaskDiscussionUiState,
    onBack: () -> Unit = {},
    onToggleCompletion: () -> Unit = {},
    onEditClicked: (String, String?) -> Unit = { _, _ -> },
    onDeleteClicked: () -> Unit = {},
    onSendMessage: () -> Unit = {},
    onUpdateInputText: (String) -> Unit = {},
    onCancelEditing: () -> Unit = {},
    onRetryDiscussionMessage: (TaskForRoomDiscussionMessage) -> Unit = {},
    onStartEditingMessage: (TaskForRoomDiscussionMessage) -> Unit = {},
    onDeleteDiscussionMessage: (TaskForRoomDiscussionMessage) -> Unit = {},
    onReportDiscussionMessage: (TaskForRoomDiscussionMessage) -> Unit = {}
) {
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        BinaryDialog(
            mainText = "Are you sure you want to delete this task?",
            firstButtonText = "Cancel",
            secondButtonText = "Delete",
            onFirstClick = { showDeleteDialog = false },
            onSecondClick = {
                showDeleteDialog = false
                onDeleteClicked()
            }
        )
    }

    val task = uiState.task
    val taskColor = TaskColor.colorFromCode(task.color)
    val cardContentTint = if (isSystemInDarkTheme()) Color.White else Color.Black

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Task Details",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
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
                actions = {
                    IconButton(onClick = onToggleCompletion) {
                        Icon(
                            imageVector = if (task.hasDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = "Toggle Complete",
                            tint = if (task.hasDone) taskColor else Color.Gray
                        )
                    }
                    IconButton(onClick = { onEditClicked(task.id, uiState.roomId) }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Task"
                        )
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Task",
                            tint = Color.Red
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (uiState.isRoomTask) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding(),
                    tonalElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        if (discussionState.editingMessage != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Editing discussion message...",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = taskColor
                                )
                                IconButton(
                                    onClick = onCancelEditing,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cancel Edit",
                                        tint = Color.Gray,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = discussionState.inputText,
                                onValueChange = onUpdateInputText,
                                placeholder = { Text("Write a message...") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(24.dp),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = taskColor,
                                    unfocusedBorderColor = Color.Gray
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = onSendMessage,
                                enabled = discussionState.inputText.isNotBlank()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send Message",
                                    tint = if (discussionState.inputText.isNotBlank()) taskColor else Color.Gray
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        if (uiState.isLoading) {
            LoadingScreen()
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                // Item 0: Task Details Header Card + Connecting Line
                item(key = "task_details_card") {
                    Column(
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = taskColor
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Task Name
                                Text(
                                    text = task.taskName.ifBlank { "Untitled Task" },
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = cardContentTint
                                )

                                // Context Description
                                Text(
                                    text = if (task.context.isNotBlank()) task.context else "No context provided.",
                                    fontSize = 14.sp,
                                    color = if (task.context.isNotBlank()) cardContentTint.copy(alpha = 0.9f) else cardContentTint.copy(alpha = 0.65f),
                                    lineHeight = 20.sp
                                )

                                val dueAt = task.dueAt
                                if (dueAt != null) {
                                    HorizontalDivider(color = cardContentTint.copy(alpha = 0.25f))

                                    // Due Date & Bell Icon at Bottom
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Notifications,
                                            contentDescription = "Due Date",
                                            tint = cardContentTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Due: ${timeHelper.formatDate(dueAt)} at ${timeHelper.formatTime(dueAt)}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = cardContentTint.copy(alpha = 0.9f)
                                        )
                                    }
                                }
                            }
                        }

                        // Connecting Vertical Line extending from Task Card down to first message
                        if (uiState.isRoomTask && discussionState.messages.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 28.dp)
                                    .width(2.dp)
                                    .height(12.dp)
                                    .background(taskColor.copy(alpha = 0.6f))
                            )
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                // Discussion Items with Left Vertical Connecting Line Thread
                if (uiState.isRoomTask) {
                    if (discussionState.messages.isEmpty()) {
                        item(key = "empty_messages") {
                            Text(
                                text = "No discussion messages yet. Start the conversation!",
                                fontSize = 13.sp,
                                color = Color.Gray,
                                modifier = Modifier.padding(start = 28.dp, top = 4.dp, bottom = 16.dp)
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = discussionState.messages,
                            key = { _, model -> model.message.id }
                        ) { index, uiModel ->
                            val isLast = index == discussionState.messages.lastIndex

                            Column(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                DiscussionMessageCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    message = uiModel.message,
                                    senderName = uiModel.senderUser?.name ?: "Member",
                                    senderProfileUrl = uiModel.senderUser?.profile ?: "",
                                    isCurrentUser = uiModel.isCurrentUser,
                                    onSyncRetryClicked = {
                                        onRetryDiscussionMessage(uiModel.message)
                                    },
                                    onUpdateClicked = { msg ->
                                        onStartEditingMessage(msg)
                                    },
                                    onDeleteClicked = { msg ->
                                        onDeleteDiscussionMessage(msg)
                                    },
                                    onReportClicked = { msg ->
                                        onReportDiscussionMessage(msg)
                                    }
                                )

                                if (!isLast) {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 28.dp)
                                            .width(2.dp)
                                            .height(12.dp)
                                            .background(taskColor.copy(alpha = 0.6f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


@Preview(showBackground = true)
@Composable
fun TaskDetailsScreenPreview() {
    val sampleTaskState = TaskDetailsUiState(
        isLoading = false,
        task = TaskForUi(
            id = "task_123",
            taskName = "Complete UI Design & Component Testing",
            context = "All components must adhere to the Glimmer and Material 3 design systems. Ensure edge-to-edge support and responsive layout.",
            dueAt = System.currentTimeMillis() + 3600000L,
            type = 1,
            priority = 2,
            hasDone = false,
            tags = "",
            color = 0
        ),
        roomId = "room_456",
        roomTitle = "Project Alpha",
        isRoomTask = true,
        belongsToDate = System.currentTimeMillis()
    )

    val sampleMessages = listOf(
        DiscussionMessageUiModel(
            message = TaskForRoomDiscussionMessage(
                id = "msg_1",
                taskForRoomId = "task_123",
                memberId = "user_2",
                message = "Hey team, please review the latest updates for this task!",
                createdAt = System.currentTimeMillis() - 3600000L,
                syncState = SYNC_STATE.SYNCED
            ),
            senderUser = RoomUser(userId = "user_2", name = "Alice Smith", email = "alice@example.com"),
            isCurrentUser = false
        ),
        DiscussionMessageUiModel(
            message = TaskForRoomDiscussionMessage(
                id = "msg_2",
                taskForRoomId = "task_123",
                memberId = "user_1",
                message = "Looks great! I will test the changes now.",
                createdAt = System.currentTimeMillis() - 1800000L,
                syncState = SYNC_STATE.SYNCED
            ),
            senderUser = RoomUser(userId = "user_1", name = "You", email = "you@example.com"),
            isCurrentUser = true
        )
    )

    TaskDetailsScreenContent(
        uiState = sampleTaskState,
        discussionState = TaskDiscussionUiState(
            taskForRoomId = "task_123",
            currentUserId = "user_1",
            messages = sampleMessages,
            inputText = "Working on the unit tests..."
        ),
        onBack = {},
        onToggleCompletion = {},
        onEditClicked = { _, _ -> },
        onDeleteClicked = {},
        onSendMessage = {},
        onUpdateInputText = {},
        onCancelEditing = {},
        onRetryDiscussionMessage = {},
        onStartEditingMessage = {},
        onDeleteDiscussionMessage = {},
        onReportDiscussionMessage = {}
    )
}
