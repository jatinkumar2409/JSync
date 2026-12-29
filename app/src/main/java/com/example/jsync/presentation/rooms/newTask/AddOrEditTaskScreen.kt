package com.example.jsync.presentation.rooms.newTask

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.helpers.ui.AddTagDialog
import com.example.jsync.core.helpers.ui.ExpiryDateTimePickerDialog
import com.example.jsync.core.helpers.ui.TimePickerComp
import com.example.jsync.ui.theme.blue20
import com.example.jsync.ui.theme.blue40
import com.example.jsync.ui.theme.blue80
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddOrEditTaskScreen(
    roomId: String,
    taskId: String? = null,
    belongsToDate: Long = System.currentTimeMillis(),
    viewModel: AddOrEditTaskViewModel = koinViewModel(),
    onBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showAddTagDialog by remember { mutableStateOf(false) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var showExpiryPickerDialog by remember { mutableStateOf(false) }
    var showAssignMembersDialog by remember { mutableStateOf(false) }

    val priorities = listOf("Low", "Medium", "High")
    val taskTypes = listOf("Expirable", "Daily", "Recurring", "Long Running")
    val colors = remember {
        listOf(
            blue40,
            Color(0xFFFF6B6B),
            Color(0xFF6BCB77),
            Color(0xFF4D96FF),
            Color(0xFFFFD93D),
            Color(0xFFB983FF)
        )
    }

    LaunchedEffect(roomId, taskId) {
        viewModel.loadTaskData(roomId = roomId, taskId = taskId)
    }

    LaunchedEffect(uiState.isSaveSuccess) {
        if (uiState.isSaveSuccess) {
            Toast.makeText(context, if (uiState.isEditMode) "Task updated" else "Task added", Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEditMode) "Edit Room Task" else "Add Room Task",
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
        }
    ) { paddingValues ->

        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = blue80)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                // Permission Warning Banner if user cannot add/edit task
                if (!uiState.canAddTask) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Room settings do not allow members to add or edit tasks.",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // Task Name Field
                OutlinedTextField(
                    value = uiState.taskName,
                    onValueChange = { viewModel.updateTaskName(it) },
                    enabled = uiState.canAddTask,
                    placeholder = { Text("What needs to be done?") },
                    label = { Text("Task Name") },
                    textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = blue80,
                        unfocusedBorderColor = Color.Gray
                    )
                )

                // Context & Description Field
                OutlinedTextField(
                    value = uiState.contextText,
                    onValueChange = { viewModel.updateContextText(it) },
                    enabled = uiState.canAddTask,
                    placeholder = { Text("Add additional details or context...") },
                    label = { Text("Context & Description") },
                    textStyle = TextStyle(fontSize = 15.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = blue80,
                        unfocusedBorderColor = Color.Gray
                    )
                )

                // Tags Section
                Text(text = "Tags", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.availableTags.forEach { tag ->
                        val selected = tag in uiState.tags
                        val color = remember { colors.random() }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) color else color.copy(alpha = 0.3f))
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) Color.Black else Color.Transparent,
                                    shape = RoundedCornerShape(50)
                                )
                                .clickable(enabled = uiState.canAddTask) { viewModel.toggleTag(tag) }
                        ) {
                            Text(
                                text = tag,
                                fontSize = 14.sp,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (uiState.canAddTask) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(blue80.copy(alpha = 0.15f))
                                .clickable { showAddTagDialog = true }
                        ) {
                            Text(
                                text = "+ Tag",
                                fontSize = 14.sp,
                                color = blue80,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Priority Section
                Text(text = "Priority", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    priorities.forEachIndexed { index, name ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = uiState.priority == index,
                                onClick = { if (uiState.canAddTask) viewModel.updatePriority(index) },
                                colors = RadioButtonDefaults.colors(selectedColor = blue80)
                            )
                            Text(text = name, fontSize = 14.sp)
                        }
                    }
                }

                // Task Type Section
                Text(text = "Task Type", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    taskTypes.forEachIndexed { index, name ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = uiState.taskType == index,
                                onClick = { if (uiState.canAddTask) viewModel.updateTaskType(index) },
                                colors = RadioButtonDefaults.colors(selectedColor = blue80)
                            )
                            Text(text = name, fontSize = 14.sp)
                        }
                    }
                }

                // Due Time Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(text = "Due Time", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        if (uiState.dueAt != null) {
                            Text(
                                text = timeHelper.formatDate(uiState.dueAt!!),
                                fontSize = 13.sp,
                                color = Color.Gray
                            )
                        }
                    }
                    Button(
                        onClick = { showTimePickerDialog = true },
                        enabled = uiState.canAddTask,
                        colors = ButtonDefaults.buttonColors(containerColor = blue80)
                    ) {
                        Text(text = if (uiState.dueAt == null) "Set Time" else "Change")
                    }
                }

                if (uiState.taskType == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Expiry Date & Time *", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (uiState.expiryTime != null) {
                                    "${timeHelper.formatDate(uiState.expiryTime!!)} • ${timeHelper.formatTime(uiState.expiryTime!!)}"
                                } else {
                                    "Required for expirable tasks"
                                },
                                fontSize = 13.sp,
                                color = if (uiState.expiryTime == null) MaterialTheme.colorScheme.error else Color.Gray
                            )
                        }
                        Button(
                            onClick = { showExpiryPickerDialog = true },
                            enabled = uiState.canAddTask,
                            colors = ButtonDefaults.buttonColors(containerColor = blue80)
                        ) {
                            Text(text = if (uiState.expiryTime == null) "Set Expiry" else "Change")
                        }
                    }
                }

                HorizontalDivider()

                // Assign Task Section
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Task Assignment",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (uiState.selectedAssignedMemberIds.isEmpty()) "Unassigned" else "${uiState.selectedAssignedMemberIds.size} Member(s) assigned",
                                    fontSize = 13.sp,
                                    color = Color.Gray
                                )
                            }
                            Button(
                                onClick = { showAssignMembersDialog = true },
                                enabled = uiState.canAssignTask && uiState.canAddTask,
                                colors = ButtonDefaults.buttonColors(containerColor = blue80)
                            ) {
                                Icon(imageVector = Icons.Default.GroupAdd, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Assign")
                            }
                        }

                        if (!uiState.canAssignTask) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Room settings do not allow members to assign tasks.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Save Button
                Button(
                    onClick = { viewModel.saveTask(belongsToDate) },
                    enabled = uiState.canAddTask &&
                        !uiState.isSaving &&
                        uiState.taskName.isNotBlank() &&
                        (uiState.taskType != 0 || uiState.expiryTime != null),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = blue80)
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                    } else {
                        Text(
                            text = if (uiState.isEditMode) "Update Room Task" else "Add Room Task",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    // Add Tag Dialog
    if (showAddTagDialog) {
        AddTagDialog(
            onDismiss = { showAddTagDialog = false },
            onAddTag = { newTag ->
                viewModel.addCustomTag(newTag)
                showAddTagDialog = false
            },
            tagsList = uiState.availableTags
        )
    }

    // Time Picker Dialog
    if (showTimePickerDialog) {
        TimePickerComp(
            onDismiss = { showTimePickerDialog = false },
            onTimeSelected = { timestamp ->
                viewModel.updateDueAt(timestamp)
                showTimePickerDialog = false
            }
        )
    }

    // Expiry Date & Time Picker Dialog
    if (showExpiryPickerDialog) {
        ExpiryDateTimePickerDialog(
            initialTimestamp = uiState.expiryTime,
            onDismiss = { showExpiryPickerDialog = false },
            onDateTimeSelected = { timestamp ->
                viewModel.updateExpiryTime(timestamp)
                showExpiryPickerDialog = false
            }
        )
    }

    // Assign Members Dialog
    if (showAssignMembersDialog) {
        AlertDialog(
            onDismissRequest = { showAssignMembersDialog = false },
            title = { Text(text = "Assign Task to Members") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.roomMembers.isEmpty()) {
                        Text(text = "No room members found", fontSize = 14.sp, color = Color.Gray)
                    } else {
                        uiState.roomMembers.forEach { memberUi ->
                            val isCurrentUser = memberUi.member.memberId == uiState.currentUserId
                            val userProfile = memberUi.user ?: if (isCurrentUser) uiState.currentUserProfile else null
                            val displayName = when {
                                isCurrentUser -> userProfile?.name?.ifBlank { null } ?: "You"
                                userProfile?.name?.isNotBlank() == true -> userProfile.name
                                else -> "Member (${memberUi.member.memberId.take(6)})"
                            }
                            val profileUrl = userProfile?.profile

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.toggleMemberAssignment(memberUi.member.memberId) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (!profileUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = profileUrl,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Surface(
                                            modifier = Modifier.size(36.dp),
                                            shape = CircleShape,
                                            color = blue80.copy(alpha = 0.2f)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Person,
                                                    contentDescription = null,
                                                    tint = blue80
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    val email = userProfile?.email
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!email.isNullOrBlank()) {
                                            Text(
                                                text = email,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Checkbox(
                                    checked = memberUi.isAssigned,
                                    onCheckedChange = { viewModel.toggleMemberAssignment(memberUi.member.memberId) },
                                    colors = CheckboxDefaults.colors(checkedColor = blue80)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAssignMembersDialog = false }) {
                    Text("Done", fontWeight = FontWeight.Bold, color = blue80)
                }
            }
        )
    }
}
