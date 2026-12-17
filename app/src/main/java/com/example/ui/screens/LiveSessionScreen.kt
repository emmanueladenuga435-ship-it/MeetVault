package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PresentToAll
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.data.VaultAssetType
import com.example.ui.MeetvaultViewModel
import com.example.ui.NoteSaveStatus
import com.example.ui.components.CameraPreviewBox
import com.example.ui.components.MeetvaultLogoBadge
import com.example.ui.components.MeetvaultWordmark
import com.example.ui.formatDuration
import com.example.ui.theme.MvBlueLight
import com.example.ui.theme.MvBluePrimary
import com.example.ui.theme.MvCardSlate
import com.example.ui.theme.MvDockCharcoal
import com.example.ui.theme.MvEmerald
import com.example.ui.theme.MvNavyCanvas
import com.example.ui.theme.MvOrangeAccent
import com.example.ui.theme.MvRecordingRed
import com.example.ui.theme.MvSurfaceElevated
import com.example.ui.theme.MvTextPrimary
import com.example.ui.theme.MvTextSecondary
import com.example.ui.theme.MvTilePalette
import com.example.ui.theme.MvVioletStart

private enum class RoomSheetMode {
    NONE,
    NOTES,
    CHAT,
    SHARE_VAULT,
    PARTICIPANTS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveSessionScreen(
    viewModel: MeetvaultViewModel,
    onOpenThinkPalFromRoom: () -> Unit,
    onLeaveCompleted: () -> Unit
) {
    val context = LocalContext.current
    val room by viewModel.activeRoom.collectAsStateWithLifecycle()
    val messages by viewModel.activeRoomMessages.collectAsStateWithLifecycle()
    val elapsed by viewModel.roomElapsedSeconds.collectAsStateWithLifecycle()
    val isRecording by viewModel.localRecordingActive.collectAsStateWithLifecycle()
    val noteTitle by viewModel.liveNoteTitle.collectAsStateWithLifecycle()
    val noteContent by viewModel.liveNoteContent.collectAsStateWithLifecycle()
    val noteTakeaways by viewModel.liveNoteTakeaways.collectAsStateWithLifecycle()
    val noteSaveStatus by viewModel.noteSaveStatus.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()

    var isMuted by remember { mutableStateOf(false) }
    var isVideoOn by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(RoomSheetMode.NONE) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var seenMessageCount by remember { mutableStateOf(0) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isVideoOn = true
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isMuted = false
        }
    }

    BackHandler {
        showLeaveDialog = true
    }

    val pulseTransition = rememberInfiniteTransition(label = "recPulse")
    val recDotColor by pulseTransition.animateColor(
        initialValue = MvRecordingRed,
        targetValue = MvRecordingRed.copy(alpha = 0.35f),
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recDot"
    )

    val unreadChatCount = (messages.size - seenMessageCount).coerceAtLeast(0)
    val members = room?.memberUids ?: listOf(viewModel.currentUserId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MvNavyCanvas)
            .statusBarsPadding()
    ) {
        // Top Bar matching Mockup 1: Recording | Meetvault | Leave
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                onClick = { viewModel.toggleRecording() },
                shape = RoundedCornerShape(20.dp),
                color = if (isRecording) MvRecordingRed.copy(alpha = 0.16f) else MvCardSlate,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (isRecording) recDotColor else MvTextSecondary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRecording) "Recording ${formatDuration(elapsed)}" else "Paused",
                        style = MaterialTheme.typography.labelMedium,
                        color = MvTextPrimary
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MeetvaultWordmark(fontSize = 20.sp)
                Text(
                    text = "${room?.roomCode ?: "LIVE"} • ${room?.capacity ?: 250} cap",
                    style = MaterialTheme.typography.labelSmall,
                    color = MvTextSecondary
                )
            }

            TextButton(
                onClick = { showLeaveDialog = true },
                modifier = Modifier.testTag("leave_room_button")
            ) {
                Text(
                    text = "Leave",
                    style = MaterialTheme.typography.titleSmall,
                    color = MvRecordingRed,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Active Shared Slide Banner if presenting
        val activeSlide = room?.activeSlideTitle.orEmpty()
        if (activeSlide.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MvBluePrimary.copy(alpha = 0.22f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PresentToAll,
                        contentDescription = null,
                        tint = MvBlueLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Presenting from Vault: $activeSlide",
                        style = MaterialTheme.typography.labelMedium,
                        color = MvTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Participant Grid
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            itemsIndexed(members) { index, memberUid ->
                val isSelf = memberUid == viewModel.currentUserId
                val displayName = if (isSelf) {
                    "${viewModel.currentUserName} (You)"
                } else if (memberUid == room?.hostId) {
                    room?.hostName ?: "Host"
                } else {
                    "Attendee ${index + 1}"
                }
                val tileColor = MvTilePalette[index % MvTilePalette.size]

                ParticipantStageTile(
                    name = displayName,
                    isMuted = if (isSelf) isMuted else false,
                    showLiveCamera = isSelf && isVideoOn,
                    tileColor = tileColor
                )
            }

            // Invite & Capacity Card when user is alone in a newly hosted space
            if (members.size == 1) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MvSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.95f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MvBlueLight,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Room Code: ${room?.roomCode ?: "---"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MvTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Share this code so attendees can join (${room?.capacity ?: 250} capacity).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MvTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Floating Dark Pill Bottom Dock matching Mockup 1
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MvDockCharcoal,
                tonalElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockControlItem(
                        icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        label = if (isMuted) "Unmute" else "Mute",
                        tint = if (isMuted) MvRecordingRed else MvTextPrimary,
                        onClick = {
                            if (isMuted) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) isMuted = false
                                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                isMuted = true
                            }
                        }
                    )

                    DockControlItem(
                        icon = if (isVideoOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        label = "Video",
                        tint = if (isVideoOn) MvEmerald else MvTextPrimary,
                        onClick = {
                            if (!isVideoOn) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) isVideoOn = true
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            } else {
                                isVideoOn = false
                            }
                        }
                    )

                    DockControlItem(
                        icon = Icons.Rounded.IosShare,
                        label = "Share",
                        onClick = { activeSheet = RoomSheetMode.SHARE_VAULT }
                    )

                    DockControlItem(
                        icon = Icons.Rounded.Groups,
                        label = "Particip..",
                        onClick = { activeSheet = RoomSheetMode.PARTICIPANTS }
                    )

                    DockControlItem(
                        icon = Icons.Rounded.ChatBubble,
                        label = "Chat",
                        badgeActive = unreadChatCount > 0,
                        onClick = {
                            seenMessageCount = messages.size
                            activeSheet = RoomSheetMode.CHAT
                        }
                    )

                    DockControlItem(
                        icon = Icons.Rounded.EditNote,
                        label = "Notes",
                        tint = if (noteSaveStatus == NoteSaveStatus.SAVED) MvOrangeAccent else MvTextPrimary,
                        onClick = { activeSheet = RoomSheetMode.NOTES },
                        testTag = "room_notes_button"
                    )

                    DockControlItem(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "ThinkPal AI",
                        tint = MvVioletStart,
                        onClick = {
                            val titleHint = noteTitle.ifBlank { room?.title ?: "Live Session" }
                            val body = buildString {
                                if (noteContent.isNotBlank()) append("Notes:\n$noteContent\n\n")
                                if (noteTakeaways.isNotBlank()) append("Takeaways:\n$noteTakeaways\n\n")
                                if (messages.isNotEmpty()) {
                                    append("Recent Chat:\n")
                                    messages.takeLast(8).forEach {
                                        append("${it.senderName}: ${it.text}\n")
                                    }
                                }
                            }
                            if (body.isNotBlank()) {
                                viewModel.attachStudyContext(titleHint, body)
                            }
                            onOpenThinkPalFromRoom()
                        }
                    )

                    // Meetvault Vault/Keep button
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                viewModel.addVaultAsset(
                                    title = "${room?.title ?: "Session"} Bookmark",
                                    assetType = VaultAssetType.NOTE,
                                    mimeType = "text/plain",
                                    localUri = "meetvault://bookmark/${room?.roomCode ?: "live"}",
                                    summaryText = noteTakeaways.ifBlank {
                                        noteContent.ifBlank { "Saved live session bookmark at ${formatDuration(elapsed)}" }
                                    },
                                    sessionTitle = room?.title ?: "Live Meeting"
                                )
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        MeetvaultLogoBadge(size = 34.dp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Vault/Keep",
                            style = MaterialTheme.typography.labelSmall,
                            color = MvTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }

    // Bottom Sheets inside Live Room
    if (activeSheet != RoomSheetMode.NONE) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = RoomSheetMode.NONE },
            containerColor = MvSurfaceElevated
        ) {
            when (activeSheet) {
                RoomSheetMode.NOTES -> {
                    LiveAutoSaveNotesSheet(
                        title = noteTitle,
                        takeaways = noteTakeaways,
                        content = noteContent,
                        saveStatus = noteSaveStatus,
                        onTitleChange = { viewModel.onLiveNoteEdited(title = it) },
                        onTakeawaysChange = { viewModel.onLiveNoteEdited(takeaways = it) },
                        onContentChange = { viewModel.onLiveNoteEdited(content = it) }
                    )
                }

                RoomSheetMode.CHAT -> {
                    LiveChatSheet(
                        messages = messages,
                        currentUserId = viewModel.currentUserId,
                        onSend = { viewModel.sendChatMessage(it) }
                    )
                }

                RoomSheetMode.SHARE_VAULT -> {
                    val items = (vaultState as? UiState.Success)?.data.orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Share Slides or Docs from Vault",
                            style = MaterialTheme.typography.titleLarge,
                            color = MvTextPrimary
                        )
                        if (items.isEmpty()) {
                            Text(
                                text = "Your Cloud Vault has no imported files yet. Add slides or documents from the Vault tab to present them here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MvTextSecondary
                            )
                        } else {
                            items.take(8).forEach { asset ->
                                Surface(
                                    onClick = {
                                        viewModel.shareVaultSlideInRoom(asset.title)
                                        activeSheet = RoomSheetMode.NONE
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MvCardSlate,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PresentToAll,
                                            contentDescription = null,
                                            tint = MvBlueLight
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(asset.title, color = MvTextPrimary, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                VaultAssetType.fromRaw(asset.assetType).label,
                                                color = MvTextSecondary,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                RoomSheetMode.PARTICIPANTS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Participants (${members.size} / ${room?.capacity ?: 250})",
                            style = MaterialTheme.typography.titleLarge,
                            color = MvTextPrimary
                        )
                        Text(
                            text = "Room Code: ${room?.roomCode ?: "---"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MvBlueLight
                        )
                        members.forEachIndexed { idx, uid ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MvCardSlate,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val label = when (uid) {
                                        viewModel.currentUserId -> "${viewModel.currentUserName} (You)"
                                        room?.hostId -> "${room?.hostName ?: "Host"} (Host)"
                                        else -> "Participant ${idx + 1}"
                                    }
                                    Text(label, color = MvTextPrimary, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                RoomSheetMode.NONE -> Unit
            }
        }
    }

    if (showLeaveDialog) {
        val isHost = room?.hostId == viewModel.currentUserId
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            containerColor = MvSurfaceElevated,
            title = { Text("Leave Meetvault Space?", color = MvTextPrimary) },
            text = {
                Text(
                    text = if (isRecording) {
                        "Your auto-saved notes and session recording (${formatDuration(elapsed)}) will be saved directly to your Cloud Library."
                    } else {
                        "Your auto-saved notes and session log will be synced to your Cloud Library."
                    },
                    color = MvTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveDialog = false
                        viewModel.leaveRoomAndSaveArtifacts(
                            endForAllIfHost = isHost,
                            onLeft = onLeaveCompleted
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MvRecordingRed)
                ) {
                    Text(if (isHost) "End & Save to Vault" else "Leave & Save", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) {
                    Text("Stay", color = MvTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ParticipantStageTile(
    name: String,
    isMuted: Boolean,
    showLiveCamera: Boolean,
    tileColor: Color
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = tileColor,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.95f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (showLiveCamera) {
                CameraPreviewBox(
                    modifier = Modifier.fillMaxSize(),
                    useFrontCamera = true
                )
            } else {
                val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "M"
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Bottom-left name & mic status badge matching Mockup 1
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = if (isMuted) MvRecordingRed else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isMuted) "$name (Muted)" else name,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DockControlItem(
    icon: ImageVector,
    label: String,
    tint: Color = MvTextPrimary,
    badgeActive: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
            if (badgeActive) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(MvBluePrimary)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MvTextSecondary,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun LiveAutoSaveNotesSheet(
    title: String,
    takeaways: String,
    content: String,
    saveStatus: NoteSaveStatus,
    onTitleChange: (String) -> Unit,
    onTakeawaysChange: (String) -> Unit,
    onContentChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Auto-Save Session Notes",
                style = MaterialTheme.typography.titleLarge,
                color = MvTextPrimary
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when (saveStatus) {
                    NoteSaveStatus.SAVED -> MvEmerald.copy(alpha = 0.18f)
                    NoteSaveStatus.SAVING -> MvOrangeAccent.copy(alpha = 0.18f)
                    NoteSaveStatus.ERROR -> MvRecordingRed.copy(alpha = 0.18f)
                    NoteSaveStatus.IDLE -> MvCardSlate
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (saveStatus == NoteSaveStatus.SAVED) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = when (saveStatus) {
                            NoteSaveStatus.SAVED -> MvEmerald
                            NoteSaveStatus.SAVING -> MvOrangeAccent
                            NoteSaveStatus.ERROR -> MvRecordingRed
                            NoteSaveStatus.IDLE -> MvTextSecondary
                        },
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = when (saveStatus) {
                            NoteSaveStatus.SAVED -> "Saved to Vault"
                            NoteSaveStatus.SAVING -> "Saving..."
                            NoteSaveStatus.ERROR -> "Retry needed"
                            NoteSaveStatus.IDLE -> "Auto-save ready"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MvTextPrimary
                    )
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = { Text("Note Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = takeaways,
            onValueChange = onTakeawaysChange,
            label = { Text("Key Takeaways & Action Items") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = content,
            onValueChange = onContentChange,
            label = { Text("Structured Session Notes") },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_note_content_input")
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun LiveChatSheet(
    messages: List<com.example.data.RoomMessage>,
    currentUserId: String,
    onSend: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(420.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Text(
            text = "Live Room Chat",
            style = MaterialTheme.typography.titleLarge,
            color = MvTextPrimary
        )
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Text(
                        text = "No chat messages yet. Start the conversation!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MvTextSecondary
                    )
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val mine = msg.senderId == currentUserId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (mine) MvBluePrimary.copy(alpha = 0.28f) else MvCardSlate,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = msg.senderName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (mine) MvBlueLight else MvOrangeAccent
                            )
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MvTextPrimary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Send message to room...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSend(draft)
                        draft = ""
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send chat message",
                    tint = MvBluePrimary
                )
            }
        }
    }
}
