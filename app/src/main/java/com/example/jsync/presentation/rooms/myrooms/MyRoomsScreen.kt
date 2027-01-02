package com.example.jsync.presentation.rooms.myrooms

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.DoorSliding
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jsync.core.helpers.timeHelper
import com.example.jsync.core.helpers.ui.LoadingScreen
import com.example.jsync.core.helpers.ui.UnreadUpdatesBadge
import com.example.jsync.data.models.TaskRoomDTO
import com.example.jsync.data.models.uiStates.MyRoomUiModel
import com.example.jsync.ui.theme.blue20
import com.example.jsync.ui.theme.blue40
import com.example.jsync.ui.theme.blue80
import org.koin.androidx.compose.koinViewModel

import androidx.compose.foundation.clickable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyRoomsScreen(
    viewModel: MyRoomsViewModel = koinViewModel(),
    navigateToNewRoom: () -> Unit = {},
    onRoomClick: (roomId: String) -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "My Rooms",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Back"
                            )
                        }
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
                onClick = navigateToNewRoom,
                containerColor = blue80
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "New Room",
                    tint = Color.White
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                uiState.isLoading && uiState.rooms.isEmpty() -> {
                    LoadingScreen()
                }

                uiState.error != null && uiState.rooms.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text =  "Unable to load rooms",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Normal
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.loadMyRooms() },
                            colors = ButtonDefaults.buttonColors(containerColor = blue80)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Retry",
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text(text = "Retry", fontSize = 16.sp)
                        }
                    }
                }

                uiState.rooms.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoorSliding,
                            contentDescription = "No rooms",
                            tint = blue40,
                            modifier = Modifier
                                .height(64.dp)
                                .width(64.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Rooms Joined Yet",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Rooms you join or create will appear here.",
                            fontSize = 14.sp,
                            color = Color.Gray
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.rooms, key = { it.room.id }) { roomItem ->
                            RoomItemCard(
                                roomItem = roomItem,
                                onClick = { onRoomClick(roomItem.room.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomItemCard(
    roomItem: MyRoomUiModel,
    onClick: () -> Unit = {}
) {
    val room = roomItem.room
    val isDisabled = room.isDeleted || roomItem.isRemoved
    val contentColor = if (isDisabled) MaterialTheme.colorScheme.onSurface else Color.White
    val secondaryContentColor = if (isDisabled) Color.Gray else Color.White.copy(alpha = 0.85f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isDisabled) { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDisabled) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isDisabled) {
                        Modifier
                    } else {
                        Modifier.background(
                            brush = Brush.linearGradient(
                                colors = listOf(blue80, blue40, blue20)
                            )
                        )
                    }
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Group,
                        contentDescription = "Room Icon",
                        tint = if (isDisabled) MaterialTheme.colorScheme.error else Color.White
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = room.title.ifBlank { "Untitled Room" },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!isDisabled && roomItem.unreadUpdatesCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    UnreadUpdatesBadge(count = roomItem.unreadUpdatesCount)
                }
            }

            if (room.isDeleted || roomItem.isRemoved) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (room.isDeleted) {
                        "This Room has been deleted"
                    } else {
                        "You were removed from ${room.title.ifBlank { "this room" }}"
                    },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Room ID: ${room.id}",
                    fontSize = 12.sp,
                    color = secondaryContentColor
                )
                if (room.createdAt > 0L) {
                    Text(
                        text = timeHelper.formatDate(room.createdAt),
                        fontSize = 12.sp,
                        color = secondaryContentColor
                    )
                }
            }
        }
    }
}

@Preview(name = "Room Card With Updates", showBackground = true)
@Composable
private fun RoomItemCardPreview() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RoomItemCard(
            roomItem = MyRoomUiModel(
                room = TaskRoomDTO(
                    id = "room-1",
                    creatorId = "user-1",
                    title = "Sprint Planning",
                    password = "",
                    createdAt = 1797960000000L
                ),
                unreadUpdatesCount = 3
            )
        )
        RoomItemCard(
            roomItem = MyRoomUiModel(
                room = TaskRoomDTO(
                    id = "room-2",
                    creatorId = "user-1",
                    title = "Backend Sync",
                    password = "",
                    createdAt = 1797960000000L
                ),
                unreadUpdatesCount = 7
            )
        )
        RoomItemCard(
            roomItem = MyRoomUiModel(
                room = TaskRoomDTO(
                    id = "room-3",
                    creatorId = "user-1",
                    title = "Release Checklist",
                    password = "",
                    createdAt = 1797960000000L
                ),
                unreadUpdatesCount = 12
            )
        )
    }
}
