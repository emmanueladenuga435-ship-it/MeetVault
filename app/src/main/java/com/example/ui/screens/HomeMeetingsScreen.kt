package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LiveRoom
import com.example.data.SessionEventType
import com.example.data.UiState
import com.example.ui.MeetvaultViewModel
import com.example.ui.components.MeetvaultLogoBadge
import com.example.ui.components.MeetvaultWordmark
import com.example.ui.theme.MvBlueLight
import com.example.ui.theme.MvBluePrimary
import com.example.ui.theme.MvCardSlate
import com.example.ui.theme.MvEmerald
import com.example.ui.theme.MvNavyCanvas
import com.example.ui.theme.MvOrangeAccent
import com.example.ui.theme.MvRecordingRed
import com.example.ui.theme.MvSurfaceElevated
import com.example.ui.theme.MvTextPrimary
import com.example.ui.theme.MvTextSecondary
import com.example.ui.theme.MvVioletEnd
import com.example.ui.theme.MvVioletStart

@Composable
fun HomeMeetingsScreen(
    viewModel: MeetvaultViewModel,
    initialOpenJoinDialog: Boolean,
    onConsumeJoinDialog: () -> Unit,
    onEnterRoom: (String) -> Unit,
    onOpenThinkPal: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenQuizzes: () -> Unit,
    onSignOutClicked: () -> Unit
) {
    val roomsState by viewModel.myRoomsState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()

    var showHostDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialOpenJoinDialog) {
        if (initialOpenJoinDialog) {
            showJoinDialog = true
            onConsumeJoinDialog()
        }
    }

    val noteCount = (notesState as? UiState.Success)?.data?.size ?: 0
    val vaultCount = (vaultState as? UiState.Success)?.data?.size ?: 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MvNavyCanvas)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MeetvaultLogoBadge(size = 42.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            MeetvaultWordmark(fontSize = 22.sp)
                            Text(
                                text = "Welcome, ${viewModel.currentUserName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MvTextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onSignOutClicked,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = MvTextSecondary
                        )
                    }
                }
            }

            // Primary Hero Actions: Host & Join
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MvSurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Comfort-Enabled Spaces",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MvTextPrimary
                                )
                                Text(
                                    text = "Meetings, webinars, seminars & orientations with cloud recording.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MvTextSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MvEmerald.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "500+ Cap",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MvEmerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { showHostDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MvOrangeAccent),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("host_session_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VideoCall,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Host Space", color = Color.White, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = { showJoinDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MvBluePrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("join_room_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MeetingRoom,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Join Code", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // ThinkPal AI Banner
            item {
                Surface(
                    onClick = onOpenThinkPal,
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.horizontalGradient(listOf(MvVioletStart, MvVioletEnd))
                        )
                        .testTag("home_thinkpal_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ThinkPal AI Companion",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Summarize meetings, study uploaded files & generate quizzes",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            // Quick Ecosystem Summary Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EcosystemTile(
                        title = "Auto Notes",
                        metric = "$noteCount saved",
                        icon = Icons.Rounded.EditNote,
                        accent = MvOrangeAccent,
                        onClick = onOpenVault,
                        modifier = Modifier.weight(1f)
                    )
                    EcosystemTile(
                        title = "Cloud Vault",
                        metric = "$vaultCount assets",
                        icon = Icons.Rounded.CloudDone,
                        accent = MvBlueLight,
                        onClick = onOpenVault,
                        modifier = Modifier.weight(1f)
                    )
                    EcosystemTile(
                        title = "Quizzes",
                        metric = "Proctored",
                        icon = Icons.Rounded.Quiz,
                        accent = MvEmerald,
                        onClick = onOpenQuizzes,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Text(
                    text = "Your Live & Recent Spaces",
                    style = MaterialTheme.typography.titleLarge,
                    color = MvTextPrimary
                )
            }

            when (val state = roomsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MvBluePrimary)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MvRecordingRed.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFFCA5A5),
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MvCardSlate,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = null,
                                        tint = MvBlueLight,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "No active spaces yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MvTextPrimary
                                    )
                                    Text(
                                        text = "Tap Host Space to launch a recorded seminar, webinar, or meeting with built-in auto-save notes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MvTextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.data, key = { it.id }) { room ->
                            RoomSummaryCard(
                                room = room,
                                onEnter = {
                                    viewModel.openExistingRoom(room)
                                    onEnterRoom(room.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHostDialog) {
        HostRoomDialog(
            onDismiss = { showHostDialog = false },
            onLaunch = { title, eventType, capacity, startRecording ->
                showHostDialog = false
                viewModel.createAndEnterRoom(
                    title = title,
                    eventType = eventType,
                    capacity = capacity,
                    startRecording = startRecording,
                    onRoomReady = onEnterRoom
                )
            }
        )
    }

    if (showJoinDialog) {
        JoinCodeDialog(
            title = "Join Live Space",
            label = "Room Code (e.g. MV7K2P)",
            confirmLabel = "Join Space",
            onDismiss = { showJoinDialog = false },
            onConfirm = { code ->
                showJoinDialog = false
                viewModel.joinAndEnterRoom(code, onEnterRoom)
            }
        )
    }
}

@Composable
private fun EcosystemTile(
    title: String,
    metric: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MvCardSlate,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = MvTextPrimary)
            Text(metric, style = MaterialTheme.typography.bodySmall, color = MvTextSecondary)
        }
    }
}

@Composable
private fun RoomSummaryCard(
    room: LiveRoom,
    onEnter: () -> Unit
) {
    val isLive = room.status == "LIVE"
    val eventType = SessionEventType.fromRaw(room.eventType)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MvCardSlate,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isLive, onClick = onEnter)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isLive) MvBluePrimary.copy(alpha = 0.22f)
                        else MvSurfaceElevated
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (room.recordingActive) Icons.Rounded.RadioButtonChecked else Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = if (room.recordingActive) MvRecordingRed else MvBlueLight
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(room.title, style = MaterialTheme.typography.titleMedium, color = MvTextPrimary)
                Text(
                    text = "${eventType.label} • Code ${room.roomCode} • ${room.capacity} cap",
                    style = MaterialTheme.typography.bodySmall,
                    color = MvTextSecondary
                )
            }
            if (isLive) {
                Button(
                    onClick = onEnter,
                    colors = ButtonDefaults.buttonColors(containerColor = MvBluePrimary),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("Enter", color = Color.White)
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MvSurfaceElevated
                ) {
                    Text(
                        text = "Ended",
                        style = MaterialTheme.typography.labelSmall,
                        color = MvTextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HostRoomDialog(
    onDismiss: () -> Unit,
    onLaunch: (String, SessionEventType, Long, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(SessionEventType.MEETING) }
    var capacitySlider by remember { mutableFloatStateOf(250f) }
    var startRecording by remember { mutableStateOf(true) }

    val eventChoices = listOf(
        SessionEventType.MEETING,
        SessionEventType.WEBINAR,
        SessionEventType.SEMINAR,
        SessionEventType.ORIENTATION
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MvSurfaceElevated,
        title = { Text("Host Live Meetvault Space", color = MvTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Session Title") },
                    placeholder = { Text("e.g. Freshman Orientation 2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Event Format", style = MaterialTheme.typography.labelMedium, color = MvTextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    eventChoices.take(2).forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MvBluePrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    eventChoices.drop(2).forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MvBluePrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Column {
                    Text(
                        text = "Virtual Room Capacity: ${capacitySlider.toInt()} participants",
                        style = MaterialTheme.typography.labelMedium,
                        color = MvTextSecondary
                    )
                    Slider(
                        value = capacitySlider,
                        onValueChange = { capacitySlider = it },
                        valueRange = 50f..1000f,
                        steps = 18,
                        colors = SliderDefaults.colors(
                            thumbColor = MvOrangeAccent,
                            activeTrackColor = MvOrangeAccent
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Auto-record to Cloud Vault",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MvTextPrimary
                    )
                    Switch(
                        checked = startRecording,
                        onCheckedChange = { startRecording = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalTitle = title.trim().ifBlank { "${selectedType.label} Session" }
                    onLaunch(finalTitle, selectedType, capacitySlider.toLong(), startRecording)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MvOrangeAccent),
                modifier = Modifier.testTag("launch_room_confirm_button")
            ) {
                Icon(Icons.Rounded.AddCircle, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Go Live", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MvTextSecondary)
            }
        }
    )
}

@Composable
fun JoinCodeDialog(
    title: String,
    label: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MvSurfaceElevated,
        title = { Text(title, color = MvTextPrimary) },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase() },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(code) },
                enabled = code.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = MvBluePrimary)
            ) {
                Text(confirmLabel, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MvTextSecondary)
            }
        }
    )
}
