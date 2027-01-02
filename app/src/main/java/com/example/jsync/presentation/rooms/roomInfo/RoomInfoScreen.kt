package com.example.jsync.presentation.rooms.roomInfo

import android.widget.Toast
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.jsync.ui.theme.blue80
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomInfoScreen(
    roomId: String,
    viewModel: RoomInfoViewModel = koinViewModel(),
    onBack: () -> Unit = {},
    onChangePasswordClicked: (String) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var showLeaveDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var pendingMemberAction by remember { mutableStateOf<Pair<MemberActionType, RoomMemberUiModel>?>(null) }

    LaunchedEffect(roomId) {
        viewModel.loadRoomInfo(roomId)
    }

    LaunchedEffect(uiState.actionMessage, uiState.error) {
        uiState.actionMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
        uiState.error?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.isRoomDeletedOrLeft) {
        if (uiState.isRoomDeletedOrLeft) {
            Toast.makeText(context, "Room removed", Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Room Info",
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
            val room = uiState.room
            if (room == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Room not found", fontSize = 16.sp, color = Color.Gray)
                }
            } else {
                val isCreator = uiState.currentUserId.isNotBlank() && uiState.currentUserId == room.creatorId
                val isCurrentUserAdmin = isCreator || uiState.members.any {
                    it.member.memberId == uiState.currentUserId && it.member.isAdmin
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Room Details Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = room.title.ifBlank { "Untitled Room" },
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = if (isCreator) "Created by You" else "Creator",
                                fontSize = 13.sp,
                                color = Color.Gray
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(12.dp))

                            // Room ID
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Room ID", fontSize = 12.sp, color = Color.Gray)
                                    Text(
                                        text = room.id,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                IconButton(onClick = {
                                    clipboardManager.setText(AnnotatedString(room.id))
                                    Toast.makeText(context, "Room ID copied", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy Room ID",
                                        tint = blue80
                                    )
                                }
                            }

                            if (isCreator) {
                                TextButton(
                                    onClick = { onChangePasswordClicked(room.id) },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text(
                                        text = "Change Room Password",
                                        color = blue80,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // Room Members Section
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "Room Members (${uiState.members.size})",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            if (uiState.members.isEmpty()) {
                                Text(
                                    text = "No member details available locally",
                                    fontSize = 14.sp,
                                    color = Color.Gray
                                )
                            } else {
                                uiState.members.forEachIndexed { index, memberUi ->
                                    if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                                    val isCurrentUser = memberUi.member.memberId == uiState.currentUserId
                                    val userProfile = memberUi.user ?: if (isCurrentUser) uiState.currentUserProfile else null

                                    val displayName = when {
                                        isCurrentUser -> userProfile?.name?.ifBlank { null } ?: "You"
                                        userProfile?.name?.isNotBlank() == true -> userProfile.name
                                        else -> "Member"
                                    }

                                    val subtitleText = when {
                                        isCurrentUser -> if (userProfile?.name.isNullOrBlank()) "" else "You"
                                        userProfile?.email?.isNotBlank() == true -> userProfile.email
                                        else -> ""
                                    }

                                    val profileUrl = userProfile?.profile

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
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
                                                    contentDescription = "Profile Picture",
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Surface(
                                                    modifier = Modifier.size(40.dp),
                                                    shape = CircleShape,
                                                    color = blue80.copy(alpha = 0.2f)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        val initial = displayName.firstOrNull { it.isLetter() }?.uppercaseChar()?.toString()
                                                        if (initial != null) {
                                                            Text(
                                                                text = initial,
                                                                fontWeight = FontWeight.Bold,
                                                                color = blue80,
                                                                fontSize = 16.sp
                                                            )
                                                        } else {
                                                            Icon(
                                                                imageVector = Icons.Default.Person,
                                                                contentDescription = null,
                                                                tint = blue80
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(12.dp))

                                            Column {
                                                Text(
                                                    text = displayName,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                if (subtitleText.isNotBlank()) {
                                                    Text(
                                                        text = subtitleText,
                                                        fontSize = 12.sp,
                                                        color = Color.Gray
                                                    )
                                                }
                                            }
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (memberUi.member.memberId == room.creatorId) {
                                                Text(
                                                    text = "Creator",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = blue80
                                                )
                                            } else if (memberUi.member.isAdmin) {
                                                Text(
                                                    text = "Admin",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.Green
                                                )
                                            }

                                            val showMemberMenu = when {
                                                isCreator -> memberUi.member.memberId != room.creatorId
                                                isCurrentUserAdmin -> !memberUi.member.isAdmin && memberUi.member.memberId != room.creatorId
                                                else -> false
                                            }

                                            if (showMemberMenu) {
                                                var menuExpanded by remember { mutableStateOf(false) }
                                                Box {
                                                    IconButton(
                                                        onClick = { menuExpanded = true },
                                                        enabled = !uiState.isActionInProgress
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.MoreVert,
                                                            contentDescription = "Member Options"
                                                        )
                                                    }
                                                    DropdownMenu(
                                                        expanded = menuExpanded,
                                                        onDismissRequest = { menuExpanded = false }
                                                    ) {
                                                        if (memberUi.member.isAdmin) {
                                                            DropdownMenuItem(
                                                                text = { Text("Demote from Admin") },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    pendingMemberAction = MemberActionType.DEMOTE_ADMIN to memberUi
                                                                }
                                                            )
                                                        } else {
                                                            DropdownMenuItem(
                                                                text = { Text("Promote to Admin") },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    pendingMemberAction = MemberActionType.PROMOTE_ADMIN to memberUi
                                                                }
                                                            )
                                                        }
                                                        DropdownMenuItem(
                                                            text = {
                                                                Text(
                                                                    text = "Remove from Group",
                                                                    color = MaterialTheme.colorScheme.error
                                                                )
                                                            },
                                                            onClick = {
                                                                menuExpanded = false
                                                                pendingMemberAction = MemberActionType.REMOVE_MEMBER to memberUi
                                                            }
                                                        )
                                                        DropdownMenuItem(
                                                            text = {
                                                                Text(
                                                                    text = "Remove and Block",
                                                                    color = MaterialTheme.colorScheme.error
                                                                )
                                                            },
                                                            onClick = {
                                                                menuExpanded = false
                                                                pendingMemberAction = MemberActionType.REMOVE_AND_BLOCK_MEMBER to memberUi
                                                            }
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

                    // Room Settings Section (Visible only to Admins)
                    if (isCurrentUserAdmin) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "Room Settings",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Allow members to create tasks",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = uiState.allowMembersToCreateTasks,
                                        onCheckedChange = { viewModel.setAllowMembersToCreateTasks(it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = blue80)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Allow members to assign tasks",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = uiState.allowMembersToAssignTasks,
                                        onCheckedChange = { viewModel.setAllowMembersToAssignTasks(it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = blue80)
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Button(
                                    onClick = { viewModel.updateRoomSettings(room.id) },
                                    enabled = uiState.hasSettingsChanged && !uiState.isActionInProgress,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = blue80,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text(text = "Update", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Leave Room Button
                    OutlinedButton(
                        onClick = { showLeaveDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Leave Room", fontWeight = FontWeight.Bold)
                    }

                    // Delete Room Button (Only for Creator)
                    if (isCreator) {
                        Button(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Delete Room", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Leave Room Confirmation Dialog
    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text(text = "Leave Room?") },
            text = { Text(text = "Are you sure you want to leave this room?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeaveDialog = false
                        viewModel.leaveRoom(roomId)
                    }
                ) {
                    Text(text = "Leave", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) {
                    Text(text = "Cancel")
                }
            }
        )
    }

    // Delete Room Confirmation Dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(text = "Delete Room?") },
            text = { Text(text = "Are you sure you want to delete this room? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteRoom(roomId)
                    }
                ) {
                    Text(text = "Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(text = "Cancel")
                }
            }
        )
    }

    // Member Action Confirmation Dialog
    pendingMemberAction?.let { (actionType, targetMember) ->
        val memberName = targetMember.user?.name?.ifBlank { null } ?: "this member"
        val (title, message) = when (actionType) {
            MemberActionType.PROMOTE_ADMIN ->
                "Promote to Admin?" to "Are you sure you want to promote $memberName to Admin?"
            MemberActionType.DEMOTE_ADMIN ->
                "Demote from Admin?" to "Are you sure you want to remove Admin privileges from $memberName?"
            MemberActionType.REMOVE_MEMBER ->
                "Remove from Group?" to "Are you sure you want to remove $memberName from this group?"
            MemberActionType.REMOVE_AND_BLOCK_MEMBER ->
                "Remove and Block?" to "Are you sure you want to remove and block $memberName from this group?"
        }

        AlertDialog(
            onDismissRequest = { pendingMemberAction = null },
            title = { Text(text = title) },
            text = { Text(text = message) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingMemberAction = null
                        when (actionType) {
                            MemberActionType.PROMOTE_ADMIN ->
                                viewModel.promoteToAdmin(roomId, targetMember.member)
                            MemberActionType.DEMOTE_ADMIN ->
                                viewModel.demoteFromAdmin(roomId, targetMember.member)
                            MemberActionType.REMOVE_MEMBER ->
                                viewModel.removeMemberFromRoom(roomId, targetMember.member)
                            MemberActionType.REMOVE_AND_BLOCK_MEMBER ->
                                viewModel.removeAndBlockMemberFromRoom(roomId, targetMember.member)
                        }
                    }
                ) {
                    Text(
                        text = "Proceed",
                        color = if (
                            actionType == MemberActionType.REMOVE_MEMBER ||
                            actionType == MemberActionType.REMOVE_AND_BLOCK_MEMBER
                        ) {
                            MaterialTheme.colorScheme.error
                        } else {
                            blue80
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingMemberAction = null }) {
                    Text(text = "Cancel")
                }
            }
        )
    }
}

private enum class MemberActionType {
    PROMOTE_ADMIN,
    DEMOTE_ADMIN,
    REMOVE_MEMBER,
    REMOVE_AND_BLOCK_MEMBER
}
