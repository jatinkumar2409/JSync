package com.example.jsync.core.helpers.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskForRoomDiscussionMessage
import com.example.jsync.ui.theme.blue20
import com.example.jsync.ui.theme.blue80

@Composable
fun DiscussionMessageCard(
    message: TaskForRoomDiscussionMessage,
    senderName: String,
    modifier: Modifier = Modifier,
    senderProfileUrl: String = "",
    isCurrentUser: Boolean = false,
    onSyncRetryClicked: () -> Unit = {},
    onUpdateClicked: (TaskForRoomDiscussionMessage) -> Unit = {},
    onDeleteClicked: (TaskForRoomDiscussionMessage) -> Unit = {},
    onReportClicked: (TaskForRoomDiscussionMessage) -> Unit = {}
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val rotation by rememberInfiniteTransition(label = "sync_rotation").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation_anim"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSystemInDarkTheme()) Color.DarkGray else blue20.copy(alpha = 0.35f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Header: Sender Avatar + Sender Name + MoreVert Dropdown Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (senderProfileUrl.isNotBlank()) {
                        AsyncImage(
                            model = senderProfileUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(32.dp),
                            shape = CircleShape,
                            color = blue80.copy(alpha = 0.25f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = blue80,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = if (isCurrentUser) "You" else senderName.ifBlank { "Member" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrentUser) blue80 else MaterialTheme.colorScheme.onSurface
                    )
                }

                // Top Right MoreVert & Dropdown Menu
                Box {
                    IconButton(
                        onClick = { menuExpanded = !menuExpanded },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More Options",
                            tint = Color.Gray,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (isCurrentUser) {
                            DropdownMenuItem(
                                text = { Text("Update") },
                                onClick = {
                                    menuExpanded = false
                                    onUpdateClicked(message)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete") },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteClicked(message)
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Report") },
                                onClick = {
                                    menuExpanded = false
                                    onReportClicked(message)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Message Body Text (Full Width)
            Text(
                text = message.message,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 21.sp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Footer: Timestamp + Edited Indicator + Sync Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val formattedTime = if (message.createdAt > 0L) timeHelper.formatTime(message.createdAt) else ""
                val editedText = if (message.version > 1L) " (edited)" else ""

                Text(
                    text = "$formattedTime$editedText",
                    fontSize = 11.sp,
                    color = Color.Gray
                )

                if (isCurrentUser) {
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (message.syncState != SYNC_STATE.SYNCED && message.syncState != SYNC_STATE.SYNCING) {
                                onSyncRetryClicked()
                            }
                        },
                        modifier = Modifier.size(16.dp)
                    ) {
                        when (message.syncState) {
                            SYNC_STATE.SYNCED -> {
                                Icon(
                                    imageVector = Icons.Default.Done,
                                    contentDescription = "Synced",
                                    tint = blue80,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            SYNC_STATE.SYNCING -> {
                                Icon(
                                    imageVector = Icons.Default.Autorenew,
                                    contentDescription = "Syncing",
                                    tint = blue80,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .rotate(rotation)
                                )
                            }
                            SYNC_STATE.TO_BE_CREATED, SYNC_STATE.TO_BE_UPDATED, SYNC_STATE.TO_BE_DELETED -> {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Pending",
                                    tint = blue80,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Default.SyncProblem,
                                    contentDescription = "Failed",
                                    tint = Color.Red,
                                    modifier = Modifier.size(16.dp)
                                )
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
fun DiscussionMessageCardPreview() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Incoming Message Sample
        DiscussionMessageCard(
            message = TaskForRoomDiscussionMessage(
                id = "msg_1",
                taskForRoomId = "task_1",
                memberId = "user_2",
                message = "Hey team, please review the latest updates for this task!",
                createdAt = System.currentTimeMillis() - 3600000L,
                syncState = SYNC_STATE.SYNCED
            ),
            senderName = "Alice Smith",
            isCurrentUser = false
        )

        // Outgoing Message Sample (Edited & Synced)
        DiscussionMessageCard(
            message = TaskForRoomDiscussionMessage(
                id = "msg_2",
                taskForRoomId = "task_1",
                memberId = "user_1",
                message = "Looks great! I will test the changes now.",
                createdAt = System.currentTimeMillis() - 1800000L,
                version = 2L,
                syncState = SYNC_STATE.SYNCED
            ),
            senderName = "You",
            isCurrentUser = true
        )

        // Outgoing Message Sample (Pending Sync)
        DiscussionMessageCard(
            message = TaskForRoomDiscussionMessage(
                id = "msg_3",
                taskForRoomId = "task_1",
                memberId = "user_1",
                message = "Added the new unit tests for discussion messages.",
                createdAt = System.currentTimeMillis(),
                syncState = SYNC_STATE.TO_BE_CREATED
            ),
            senderName = "You",
            isCurrentUser = true
        )
    }
}
