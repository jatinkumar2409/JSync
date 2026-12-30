package com.example.jsync.core.helpers.ui

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.models.TaskDTO
import com.example.jsync.ui.theme.TaskColor
import com.example.jsync.ui.theme.blue20
import com.example.jsync.ui.theme.blue40
import com.example.jsync.ui.theme.blue80
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

//@Preview(showSystemUi = true)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTaskModal(
    task_: TaskDTO = TaskDTO(
        id = "",
        taskName = "",
        userId = "",
        dueAt = null,
        type = 1,
        priority = 1,
        hasDone = false,
        tags = ""
    ),
    onDismiss: () -> Unit = {},
    onAddTag: (String) -> Unit = {},
    onAddTask: (TaskDTO) -> Unit = {},
    tagsList: List<String> = listOf("Meeting", "Home", "General", "Undone"),
    date: Long
) {

    var taskName by remember { mutableStateOf(task_.taskName) }

    var showDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val tags = remember { task_.tags.split(",").toMutableStateList() }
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

    var prioritySelection by remember { mutableIntStateOf(task_.priority) }
    var taskTypeSelection by remember { mutableIntStateOf(task_.type.takeIf { it in 1..3 } ?: 1) }
    var colorSelection by remember { mutableIntStateOf(task_.color) }
    var dueTime by remember { mutableStateOf<Long?>(task_.dueAt) }

    val priorities = listOf("Low", "Medium", "High")
    val taskTypes = listOf(1 to "Daily", 2 to "Recurring", 3 to "Long Running")

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var timeDialog by remember { mutableStateOf(false) }
    var dueDateTimeDialog by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        contentWindowInsets = { WindowInsets(0.dp) },
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.5f))
        }
    ) {

        if (showDialog) {
            AddTagDialog(
                onDismiss = { showDialog = false },
                onAddTag = {
                    onAddTag(it)
                    showDialog = false
                },
                tagsList = tagsList
            )
        }

        if (timeDialog) {
            TimePickerComp(
                onDismiss = { timeDialog = false }
            ) {
                dueTime = it
                timeDialog = false
            }
        }

        if (dueDateTimeDialog) {
            DueDateTimePickerDialog(
                initialTimestamp = dueTime,
                onDismiss = { dueDateTimeDialog = false },
                onDateTimeSelected = {
                    dueTime = it
                    dueDateTimeDialog = false
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(blue80, blue40, blue20)
                    ),
                    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
                )
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = taskName,
                onValueChange = { taskName = it },
                placeholder = {
                    Text(
                        "What do you need to do?",
                        fontSize = 20.sp,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                },
                textStyle = TextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    cursorColor = Color.White
                ),
                shape = RoundedCornerShape(18.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                tagsList.forEach { tag ->

                    val selected = tag in tags
                    val color = remember { colors.random() }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) color else color.copy(alpha = 0.35f)
                            )
                            .border(
                                width = if (selected) 2.dp else 0.dp,
                                color = Color.White.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(50)
                            )
                            .clickable {
                                if (selected) tags.remove(tag)
                                else tags.add(tag)
                            }
                    ) {
                        Text(
                            text = tag,
                            fontSize = 14.sp,
                            color = Color.White,
                            modifier = Modifier.padding(
                                horizontal = 12.dp,
                                vertical = 6.dp
                            )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.15f))
                        .clickable { showDialog = true }
                ) {
                    Text(
                        text = "+",
                        fontSize = 18.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Priority",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                priorities.forEachIndexed { index, s ->

                    Row(verticalAlignment = Alignment.CenterVertically) {

                        RadioButton(
                            selected = prioritySelection == index,
                            onClick = { prioritySelection = index },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = Color.White
                            )
                        )

                        Text(
                            text = s,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Task Type",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                taskTypes.forEach { (typeCode, label) ->

                    Row(verticalAlignment = Alignment.CenterVertically) {

                        RadioButton(
                            selected = taskTypeSelection == typeCode,
                            onClick = { taskTypeSelection = typeCode },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = Color.White
                            )
                        )

                        Text(
                            text = label,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (taskTypeSelection == 3) "Due Date & Time" else "Due Time",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = {
                        if (taskTypeSelection == 3) dueDateTimeDialog = true else timeDialog = true
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = blue40
                    )
                ) {
                    Text(
                        text = when {
                            dueTime != null && taskTypeSelection == 3 ->
                                "${timeHelper.formatDate(dueTime!!)} • ${timeHelper.formatTime(dueTime!!)}"
                            dueTime != null -> timeHelper.formatTime(dueTime!!)
                            taskTypeSelection == 3 -> "Set Date & Time"
                            else -> "Set Time"
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Card Color",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(10.dp))
            TaskColorPicker(
                selectedColorCode = colorSelection,
                onColorSelected = { colorSelection = it },
                selectedBorderColor = Color.White
            )

            Spacer(modifier = Modifier.height(28.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {

                Button(
                    onClick = {
                        if(taskName.trim().isEmpty()){
                            Log.w("AddTaskModal", "Task Name is empty")
                            Toast.makeText(context, "Task Name is empty", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val task = TaskDTO(
                            id = if(task_.id.trim().isEmpty())  UUID.randomUUID().toString() else task_.id ,
                            taskName = taskName,
                            userId = "", dueAt = dueTime ,
                            type = taskTypeSelection,
                            priority = prioritySelection,
                            hasDone = task_.hasDone,
                            tags = tags.joinToString(",") ,
                            color = colorSelection,
                            belongsToDate = if(System.currentTimeMillis() >= timeHelper.getEndOfDay(date)) System.currentTimeMillis() else date
                        )
                      onAddTask(task)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .fillMaxWidth(0.35f),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = blue40
                    )
                ) {
                    Text(
                        text = if(task_.taskName.trim().isEmpty()) "Add Task" else "Update Task",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun AddTagDialog(
    onDismiss: () -> Unit,
    onAddTag: (String) -> Unit,
    tagsList: List<String>
) {

    Dialog(onDismissRequest = onDismiss) {

        var tagName by remember { mutableStateOf("") }

        Card(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .wrapContentHeight(),
            colors = CardDefaults.cardColors(
                containerColor = if (isSystemInDarkTheme()) Color.DarkGray else Color.White
            )
        ) {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {

                Text(
                    text = "Add Tag",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = blue40
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = tagName,
                    onValueChange = { tagName = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {

                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }

                    TextButton(
                        onClick = {
                            val trimmed = tagName.trim()
                            if (trimmed.isNotEmpty() && tagsList.none { it.equals(trimmed, ignoreCase = true) }) {
                                onAddTag(trimmed)
                            }
                            onDismiss()
                        }
                    ) {
                        Text("Add")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DueDateTimePickerDialog(
    initialTimestamp: Long? = null,
    onDismiss: () -> Unit = {},
    onDateTimeSelected: (timestamp: Long) -> Unit = {}
) {
    val zoneId = ZoneId.systemDefault()
    val initialDateTime = remember(initialTimestamp) {
        if (initialTimestamp != null) {
            Instant.ofEpochMilli(initialTimestamp).atZone(zoneId).toLocalDateTime()
        } else {
            LocalDateTime.now()
        }
    }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDateTime
            .toLocalDate()
            .atStartOfDay(ZoneId.of("UTC"))
            .toInstant()
            .toEpochMilli()
    )

    if (selectedDate == null) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis ?: return@TextButton
                        selectedDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.of("UTC"))
                            .toLocalDate()
                    }
                ) {
                    Text("Next")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    } else {
        TimePickerComp(
            title = "Due Time",
            initialHour = initialDateTime.hour,
            initialMinute = initialDateTime.minute,
            selectedDate = selectedDate!!,
            onDismiss = onDismiss,
            onTimeSelected = onDateTimeSelected
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerComp(
    title: String = "Due Time",
    initialHour: Int = LocalTime.now().hour,
    initialMinute: Int = LocalTime.now().minute,
    selectedDate: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit = {},
    onTimeSelected: (timestamp: Long) -> Unit = {}
) {

    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )

    Dialog(onDismissRequest = onDismiss) {

        Card(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .wrapContentHeight(),
            colors = CardDefaults.cardColors(
                containerColor = if (isSystemInDarkTheme()) Color.DarkGray else Color.White
            )
        ) {

            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = blue40
                )

                Spacer(modifier = Modifier.height(12.dp))

                TimePicker(state = timePickerState)

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        val hour = timePickerState.hour
                        val minute = timePickerState.minute

                        val selectedTime = LocalTime.of(hour, minute)
                        val localDateTime = LocalDateTime.of(selectedDate, selectedTime)

                        val timestamp = localDateTime
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()

                        Log.d("tag", timestamp.toString())

                        onTimeSelected(timestamp)
                    }
                ) {
                    Text("Add")
                }
            }
        }
    }
}

@Composable
fun TaskColorPicker(
    selectedColorCode: Int,
    onColorSelected: (Int) -> Unit,
    enabled: Boolean = true,
    selectedBorderColor: Color = Color.White,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TaskColor.entries.forEach { taskColor ->
            val isSelected = taskColor.code == selectedColorCode
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(taskColor.color)
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) selectedBorderColor else selectedBorderColor.copy(alpha = 0.35f),
                        shape = CircleShape
                    )
                    .clickable(enabled = enabled) { onColorSelected(taskColor.code) },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "${taskColor.label} selected",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}