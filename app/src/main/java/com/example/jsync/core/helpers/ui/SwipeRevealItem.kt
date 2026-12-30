package com.example.jsync.core.helpers.ui

import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Task
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.models.TaskForUi
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.ui.theme.TaskColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SwipeToRevealItem(
    taskForUI: TaskForUi,
    onFailedDeleteWarningClicked: () -> Unit = {},
    onSyncClicked: () -> Unit = {},
    onDelete: () -> Unit = {},
    onEdit: () -> Unit = {},
    onDoneToggle: (Boolean) -> Unit = {},
    onClick: () -> Unit = {}
) {
    val offsetX = remember { Animatable(initialValue = 0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val actionWidth = 128.dp
    val actionWidthPx = remember { with(density) { actionWidth.toPx() } }

    Box(modifier = Modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isSystemInDarkTheme()) Color.DarkGray else Color.White
            )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.width(actionWidth),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        IconButton(onClick = {
                            onEdit()
                            scope.launch { offsetX.animateTo(0f) }
                        }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "edit",
                                tint = if (isSystemInDarkTheme()) Color.White else Color.Black
                            )
                        }
                        IconButton(onClick = {
                            onDoneToggle(!taskForUI.hasDone)
                            scope.launch { offsetX.animateTo(0f) }
                        }) {
                            Icon(
                                imageVector = if (taskForUI.hasDone) Icons.Outlined.Cancel else Icons.Default.Check,
                                contentDescription = "done or undone",
                                tint = if (isSystemInDarkTheme()) Color.White else Color.Black
                            )
                        }
                        IconButton(onClick = {
                            onDelete()
                            scope.launch { offsetX.animateTo(0f) }
                        }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "delete",
                                tint = if (isSystemInDarkTheme()) Color.White else Color.Black
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.width(actionWidth),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = {
                            onEdit()
                            scope.launch { offsetX.animateTo(0f) }
                        }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "edit",
                                tint = if (isSystemInDarkTheme()) Color.White else Color.Black
                            )
                        }
                        IconButton(onClick = {
                            onDoneToggle(!taskForUI.hasDone)
                            scope.launch { offsetX.animateTo(0f) }
                        }) {
                            Icon(
                                imageVector = if (taskForUI.hasDone) Icons.Outlined.Cancel else Icons.Default.Check,
                                contentDescription = "done or undone",
                                tint = if (isSystemInDarkTheme()) Color.White else Color.Black
                            )
                        }
                        IconButton(onClick = {
                            onDelete()
                            scope.launch { offsetX.animateTo(0f) }
                        }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "delete",
                                tint = if (isSystemInDarkTheme()) Color.White else Color.Black
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
        TaskItem(
            task = taskForUI,
            offsetX = offsetX,
            scope = scope,
            actionWidthPx = actionWidthPx,
            onSyncClicked = onSyncClicked,
            onFailedDeleteWarningClicked = onFailedDeleteWarningClicked,
            onClick = onClick
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TaskItem(
    task: TaskForUi = TaskForUi(
        id = "",
        taskName = "My task",
        dueAt = 0L,
        type = 1,
        priority = 1,
        hasDone = false,
        tags = "",
        syncState = SYNC_STATE.FAILED_DELETE
    ),
    offsetX: Animatable<Float, AnimationVector1D> = Animatable(1f),
    scope: CoroutineScope = rememberCoroutineScope(),
    actionWidthPx: Float = 0.0f,
    onSyncClicked: () -> Unit = {},
    onFailedDeleteWarningClicked: () -> Unit = {},
    onClick: () -> Unit = {}
) {
    val rotation = if (task.syncState == SYNC_STATE.SYNCING) {
        val transition = rememberInfiniteTransition(label = "sync_rotation")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rotation_anim"
        ).value
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        scope.launch {
                            val newOffSet = (offsetX.value + dragAmount).coerceIn(-actionWidthPx, actionWidthPx)
                            offsetX.snapTo(newOffSet)
                        }
                    },
                    onDragEnd = {
                        val midWidth = actionWidthPx / 2
                        when {
                            offsetX.value > midWidth -> {
                                scope.launch {
                                    offsetX.animateTo(
                                        targetValue = actionWidthPx,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessLow
                                        )
                                    )
                                }
                            }
                            offsetX.value < -midWidth -> {
                                scope.launch {
                                    offsetX.animateTo(
                                        targetValue = -actionWidthPx,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessLow
                                        )
                                    )
                                }
                            }
                            else -> {
                                scope.launch {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessLow
                                        )
                                    )
                                }
                            }
                        }
                    }
                )
            }
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() },
            elevation = CardDefaults.cardElevation(
                defaultElevation = if (task.hasDone) 0.dp else 4.dp
            ),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = TaskColor.colorFromCode(task.color)
                    )
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val contentTint = if (isSystemInDarkTheme()) Color.White else Color.Black
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = if (task.hasDone) Icons.Default.TaskAlt else Icons.Outlined.Task,
                            contentDescription = "tasks",
                            tint = contentTint
                        )
                        if (task.type == 3) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.HourglassTop,
                                contentDescription = "Long running task",
                                tint = contentTint,
                                modifier = Modifier.width(18.dp).height(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = task.taskName,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = contentTint
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (task.dueAt != null) {
                            if (task.type == 3) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.padding(end = if (!task.isCreatedByMe) 12.dp else 0.dp)
                                ) {
                                    Text(
                                        text = timeHelper.formatTime(task.dueAt),
                                        fontSize = 13.sp,
                                        color = contentTint
                                    )
                                    Text(
                                        text = timeHelper.formatDate(task.dueAt),
                                        fontSize = 11.sp,
                                        color = contentTint.copy(alpha = 0.85f)
                                    )
                                }
                            } else {
                                Text(
                                    text = timeHelper.formatTime(task.dueAt),
                                    color = contentTint,
                                    modifier = Modifier.padding(end = if (!task.isCreatedByMe) 12.dp else 0.dp)
                                )
                            }
                        }
                        if (task.isCreatedByMe) {
                            IconButton(onClick = {
                                if (task.syncState != SYNC_STATE.SYNCED && task.syncState != SYNC_STATE.SYNCING) {
                                    onSyncClicked()
                                }
                            }) {
                                Icon(
                                    modifier = Modifier.rotate(rotation),
                                    imageVector = when (task.syncState) {
                                        SYNC_STATE.SYNCED -> Icons.Default.Done
                                        SYNC_STATE.FAILED_DELETE -> Icons.Default.Warning
                                        else -> Icons.Default.Autorenew
                                    },
                                    contentDescription = "sync"
                                )
                            }
                        }
                        if (task.unreadDiscussionCount > 0) {
                            UnreadUpdatesDot(
                                count = task.unreadDiscussionCount,
                                size = 10.dp,
                                borderColor = Color.White,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Preview(name = "Task Card With Updates", showBackground = true)
@Composable
private fun TaskItemWithUpdatesPreview() {
    Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TaskItem(
            task = TaskForUi(
                id = "1",
                taskName = "Review WebSocket PR",
                dueAt = 1797960000000L,
                type = 1,
                priority = 1,
                hasDone = false,
                tags = "Work",
                syncState = SYNC_STATE.SYNCED,
                unreadDiscussionCount = 2,
                color = 0
            ),
            offsetX = remember { Animatable(0f) }
        )
        TaskItem(
            task = TaskForUi(
                id = "2",
                taskName = "Fix Calendar Markers",
                dueAt = 1797960000000L,
                type = 3,
                priority = 2,
                hasDone = false,
                tags = "UI",
                syncState = SYNC_STATE.TO_BE_UPDATED,
                unreadDiscussionCount = 6,
                color = 1
            ),
            offsetX = remember { Animatable(0f) }
        )
        TaskItem(
            task = TaskForUi(
                id = "3",
                taskName = "Deploy Production Build",
                dueAt = 1797960000000L,
                type = 2,
                priority = 3,
                hasDone = true,
                tags = "Release",
                syncState = SYNC_STATE.SYNCED,
                unreadDiscussionCount = 11,
                color = 3
            ),
            offsetX = remember { Animatable(0f) }
        )
    }
}
