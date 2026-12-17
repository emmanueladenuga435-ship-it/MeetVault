package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.MeetingNote
import com.example.data.NoteSourceType
import com.example.data.UiState
import com.example.data.VaultAssetType
import com.example.data.VaultItem
import com.example.ui.MeetvaultViewModel
import com.example.ui.formatDuration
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
import com.example.ui.theme.MvVioletStart
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultLibraryScreen(
    viewModel: MeetvaultViewModel,
    onStudyInThinkPal: (String, String) -> Unit
) {
    val context = LocalContext.current
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()

    var selectedFilter by remember { mutableStateOf<VaultAssetType?>(null) }
    var editingNote by remember { mutableStateOf<MeetingNote?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var selectedVaultItem by remember { mutableStateOf<VaultItem?>(null) }

    // Audio memo recording state
    var isRecordingAudio by remember { mutableStateOf(false) }
    var audioStartMs by remember { mutableLongStateOf(0L) }
    var audioFilePath by remember { mutableStateOf<String?>(null) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var playingUri by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                mediaRecorder?.release()
            } catch (_: Exception) {
            }
            try {
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
        }
    }

    fun startAudioRecording() {
        try {
            val outFile = File(context.filesDir, "mv_audio_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setOutputFile(outFile.absolutePath)
            recorder.prepare()
            recorder.start()
            mediaRecorder = recorder
            audioFilePath = outFile.absolutePath
            audioStartMs = System.currentTimeMillis()
            isRecordingAudio = true
        } catch (_: Exception) {
            isRecordingAudio = false
        }
    }

    fun stopAudioRecordingAndSave() {
        val elapsedSec = ((System.currentTimeMillis() - audioStartMs) / 1000L).coerceAtLeast(1L)
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null
        isRecordingAudio = false
        val path = audioFilePath
        if (!path.isNullOrBlank()) {
            viewModel.addVaultAsset(
                title = "Voice Study Memo",
                assetType = VaultAssetType.AUDIO,
                mimeType = "audio/mp4",
                localUri = Uri.fromFile(File(path)).toString(),
                summaryText = "Recorded audio memo (${formatDuration(elapsedSec)})",
                sessionTitle = "Audio Vault",
                durationSeconds = elapsedSec,
                fileSizeLabel = formatDuration(elapsedSec)
            )
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startAudioRecording()
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "Session Snapshot"
            viewModel.addVaultAsset(
                title = name,
                assetType = VaultAssetType.PHOTO,
                mimeType = context.contentResolver.getType(uri) ?: "image/*",
                localUri = uri.toString(),
                summaryText = "Imported visual note or whiteboard photo.",
                sessionTitle = "Cloud Library",
                fileSizeLabel = "Image"
            )
        }
    }

    // Zero-permission SAF document / slide / audio picker
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val name = queryDisplayName(context, uri) ?: "Imported File"
            val assetType = when {
                mime.startsWith("audio/") -> VaultAssetType.AUDIO
                mime.startsWith("image/") -> VaultAssetType.PHOTO
                name.endsWith(".ppt", true) || name.endsWith(".pptx", true) || mime.contains("presentation") -> VaultAssetType.SLIDE
                else -> VaultAssetType.DOCUMENT
            }
            val extractedSnippet = readTextPreviewIfPlain(context, uri, mime)
            viewModel.addVaultAsset(
                title = name,
                assetType = assetType,
                mimeType = mime,
                localUri = uri.toString(),
                summaryText = extractedSnippet.ifBlank { "Imported ${assetType.label} ready for ThinkPal AI study." },
                sessionTitle = "Uploaded Materials",
                fileSizeLabel = assetType.label
            )
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Cloud Library & Notes",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MvTextPrimary
                )
                Text(
                    text = "Recordings, auto-saved notes, slides, documents, photos & audio",
                    style = MaterialTheme.typography.bodySmall,
                    color = MvTextSecondary
                )
            }

            // Action strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VaultActionButton(
                        icon = Icons.Rounded.UploadFile,
                        label = "Import Docs/Slides",
                        color = MvBluePrimary,
                        onClick = {
                            documentPickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/*",
                                    "application/vnd.ms-powerpoint",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "audio/*"
                                )
                            )
                        }
                    )
                    VaultActionButton(
                        icon = Icons.Rounded.Image,
                        label = "Add Photo",
                        color = MvEmerald,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                    VaultActionButton(
                        icon = if (isRecordingAudio) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        label = if (isRecordingAudio) "Stop Audio" else "Record Audio",
                        color = if (isRecordingAudio) MvRecordingRed else MvVioletStart,
                        onClick = {
                            if (isRecordingAudio) {
                                stopAudioRecordingAndSave()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) startAudioRecording()
                                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    )
                    VaultActionButton(
                        icon = Icons.Rounded.EditNote,
                        label = "New Note",
                        color = MvOrangeAccent,
                        onClick = {
                            editingNote = null
                            showNoteDialog = true
                        }
                    )
                }
            }

            // Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MvBluePrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                    VaultAssetType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedFilter == type,
                            onClick = { selectedFilter = type },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MvBluePrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Saved Notes Section (shown under All or Note filter)
            if (selectedFilter == null || selectedFilter == VaultAssetType.NOTE) {
                item {
                    Text(
                        text = "Auto-Saved Notes & Study Guides",
                        style = MaterialTheme.typography.titleMedium,
                        color = MvTextPrimary
                    )
                }
                when (val nState = notesState) {
                    is UiState.Loading -> item {
                        CircularProgressIndicator(color = MvOrangeAccent, modifier = Modifier.size(28.dp))
                    }
                    is UiState.Error -> item {
                        Text(nState.message, color = MvRecordingRed)
                    }
                    is UiState.Success -> {
                        if (nState.data.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MvCardSlate,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No notes yet. Take live notes inside a meeting or create one above.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MvTextSecondary,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            items(nState.data, key = { "note_${it.id}" }) { note ->
                                NoteCard(
                                    note = note,
                                    onEdit = {
                                        editingNote = note
                                        showNoteDialog = true
                                    },
                                    onStudyWithAi = {
                                        onStudyInThinkPal(
                                            note.title,
                                            "${note.takeaways}\n\n${note.content}"
                                        )
                                    },
                                    onDelete = { viewModel.deleteNote(note.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Cloud Library Files & Recordings
            item {
                Text(
                    text = "Vault Assets & Recordings",
                    style = MaterialTheme.typography.titleMedium,
                    color = MvTextPrimary
                )
            }
            when (val vState = vaultState) {
                is UiState.Loading -> item {
                    CircularProgressIndicator(color = MvBluePrimary, modifier = Modifier.size(28.dp))
                }
                is UiState.Error -> item {
                    Text(vState.message, color = MvRecordingRed)
                }
                is UiState.Success -> {
                    val filtered = if (selectedFilter == null) {
                        vState.data
                    } else {
                        vState.data.filter { VaultAssetType.fromRaw(it.assetType) == selectedFilter }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MvCardSlate,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No vault files match this filter yet. Record a live session or import documents, slides, photos, or audio.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MvTextSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(filtered, key = { "vault_${it.id}" }) { item ->
                            VaultAssetCard(
                                item = item,
                                isPlaying = playingUri == item.localUri,
                                onToggleAudio = {
                                    if (playingUri == item.localUri) {
                                        mediaPlayer?.stop()
                                        mediaPlayer?.release()
                                        mediaPlayer = null
                                        playingUri = null
                                    } else {
                                        try {
                                            mediaPlayer?.release()
                                            val mp = MediaPlayer().apply {
                                                setDataSource(context, Uri.parse(item.localUri))
                                                prepare()
                                                start()
                                                setOnCompletionListener {
                                                    playingUri = null
                                                }
                                            }
                                            mediaPlayer = mp
                                            playingUri = item.localUri
                                        } catch (_: Exception) {
                                            playingUri = null
                                        }
                                    }
                                },
                                onInspect = { selectedVaultItem = item },
                                onDelete = { viewModel.deleteVaultAsset(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        NoteEditorDialog(
            initial = editingNote,
            onDismiss = { showNoteDialog = false },
            onSave = { title, sessionTitle, takeaways, content ->
                showNoteDialog = false
                viewModel.saveStandaloneNote(
                    noteId = editingNote?.id,
                    title = title,
                    sessionTitle = sessionTitle,
                    content = content,
                    takeaways = takeaways,
                    sourceType = NoteSourceType.fromRaw(editingNote?.sourceType ?: NoteSourceType.STUDY_NOTE.name)
                )
            }
        )
    }

    if (selectedVaultItem != null) {
        val asset = selectedVaultItem!!
        ModalBottomSheet(
            onDismissRequest = { selectedVaultItem = null },
            containerColor = MvSurfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(asset.title, style = MaterialTheme.typography.titleLarge, color = MvTextPrimary)
                Text(
                    text = "${VaultAssetType.fromRaw(asset.assetType).label} • ${asset.sessionTitle} • ${asset.fileSizeLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MvTextSecondary
                )
                if (VaultAssetType.fromRaw(asset.assetType) == VaultAssetType.PHOTO && asset.localUri.isNotBlank()) {
                    AsyncImage(
                        model = Uri.parse(asset.localUri),
                        contentDescription = asset.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
                Text(
                    text = asset.summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MvTextPrimary
                )
                Button(
                    onClick = {
                        selectedVaultItem = null
                        onStudyInThinkPal(asset.title, asset.summaryText)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MvVioletStart),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Study with ThinkPal AI", color = Color.White)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun VaultActionButton(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.2f),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MvTextPrimary)
        }
    }
}

@Composable
private fun NoteCard(
    note: MeetingNote,
    onEdit: () -> Unit,
    onStudyWithAi: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        onClick = onEdit,
        shape = RoundedCornerShape(16.dp),
        color = MvCardSlate,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MvTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row {
                    IconButton(onClick = onStudyWithAi) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Ask ThinkPal AI",
                            tint = MvVioletStart
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete note",
                            tint = MvTextSecondary
                        )
                    }
                }
            }
            Text(
                text = "${NoteSourceType.fromRaw(note.sourceType).label} • ${note.sessionTitle}",
                style = MaterialTheme.typography.labelSmall,
                color = MvOrangeAccent
            )
            if (note.content.isNotBlank()) {
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MvTextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun VaultAssetCard(
    item: VaultItem,
    isPlaying: Boolean,
    onToggleAudio: () -> Unit,
    onInspect: () -> Unit,
    onDelete: () -> Unit
) {
    val type = VaultAssetType.fromRaw(item.assetType)
    val (icon, tint) = when (type) {
        VaultAssetType.RECORDING -> Icons.Rounded.VideoLibrary to MvRecordingRed
        VaultAssetType.NOTE -> Icons.Rounded.EditNote to MvOrangeAccent
        VaultAssetType.DOCUMENT -> Icons.Rounded.Description to MvBlueLight
        VaultAssetType.SLIDE -> Icons.Rounded.Slideshow to MvAmberOrBlue()
        VaultAssetType.PHOTO -> Icons.Rounded.Image to MvEmerald
        VaultAssetType.AUDIO -> Icons.Rounded.AudioFile to MvVioletStart
    }

    Surface(
        onClick = onInspect,
        shape = RoundedCornerShape(16.dp),
        color = MvCardSlate,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${type.label} • ${item.fileSizeLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MvTextSecondary
                )
            }
            if (type == VaultAssetType.AUDIO && item.localUri.isNotBlank()) {
                IconButton(onClick = onToggleAudio) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Stop audio" else "Play audio",
                        tint = MvEmerald
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete asset",
                    tint = MvTextSecondary
                )
            }
        }
    }
}

@Composable
private fun MvAmberOrBlue(): Color = MvOrangeAccent

@Composable
private fun NoteEditorDialog(
    initial: MeetingNote?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var sessionTitle by remember { mutableStateOf(initial?.sessionTitle ?: "Personal Study") }
    var takeaways by remember { mutableStateOf(initial?.takeaways ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MvSurfaceElevated,
        title = { Text(if (initial == null) "New Study Note" else "Edit Note", color = MvTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sessionTitle,
                    onValueChange = { sessionTitle = it },
                    label = { Text("Session / Course") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = takeaways,
                    onValueChange = { takeaways = it },
                    label = { Text("Key Takeaways") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Notes") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, sessionTitle, takeaways, content) },
                colors = ButtonDefaults.buttonColors(containerColor = MvOrangeAccent),
                modifier = Modifier.testTag("save_note_dialog_button")
            ) {
                Text("Save to Vault", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MvTextSecondary)
            }
        }
    )
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    } catch (_: Exception) {
        null
    }
}

private fun readTextPreviewIfPlain(context: Context, uri: Uri, mimeType: String): String {
    if (!mimeType.startsWith("text/")) return ""
    return try {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            reader.readText().take(4000)
        }.orEmpty()
    } catch (_: Exception) {
        ""
    }
}
