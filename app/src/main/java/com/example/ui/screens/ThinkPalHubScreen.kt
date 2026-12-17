package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Quiz
import com.example.data.SessionEventType
import com.example.data.UiState
import com.example.ui.MeetvaultViewModel
import com.example.ui.components.MeetvaultLogoBadge
import com.example.ui.formatDuration
import com.example.ui.theme.MvBlueLight
import com.example.ui.theme.MvBluePrimary
import com.example.ui.theme.MvCardSlate
import com.example.ui.theme.MvDarkSlateCard
import com.example.ui.theme.MvEmerald
import com.example.ui.theme.MvNavyCanvas
import com.example.ui.theme.MvOrangeAccent
import com.example.ui.theme.MvRecordingRed
import com.example.ui.theme.MvSlateCard
import com.example.ui.theme.MvSurfaceElevated
import com.example.ui.theme.MvTextPrimary
import com.example.ui.theme.MvTextSecondary
import com.example.ui.theme.MvVioletEnd
import com.example.ui.theme.MvVioletStart

private enum class HubSheet {
    NONE,
    NOTES_PICKER,
    UPLOADED_STUDY,
    GENERATE_NOTES,
    GENERATE_QUIZ,
    HISTORY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThinkPalHubScreen(
    viewModel: MeetvaultViewModel,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpenChat: () -> Unit,
    onStartGeneratedQuiz: (Quiz) -> Unit
) {
    val context = LocalContext.current
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val studyGuideState by viewModel.studyGuideState.collectAsStateWithLifecycle()
    val studyGuideStreaming by viewModel.studyGuideStreaming.collectAsStateWithLifecycle()
    val aiQuizGenState by viewModel.aiQuizGenState.collectAsStateWithLifecycle()

    var activeSheet by remember { mutableStateOf(HubSheet.NONE) }

    val photoStudyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bitmap = decodeScaledBitmap(context, uri)
            viewModel.attachStudyContext(
                title = "Uploaded Study Image",
                body = "Analyze the attached study photo/slide and explain the key ideas.",
                bitmap = bitmap
            )
            activeSheet = HubSheet.NONE
            onOpenChat()
        }
    }

    val docStudyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val textSnippet = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText().take(5000)
                }.orEmpty()
            } catch (_: Exception) {
                ""
            }
            viewModel.attachStudyContext(
                title = "Uploaded Study File",
                body = textSnippet.ifBlank { "Help me study the uploaded document." }
            )
            activeSheet = HubSheet.NONE
            onOpenChat()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MvNavyCanvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header matching Mockup 2: < Back | ThinkPal AI | Logo
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (showBackButton) {
                    TextButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MvBlueLight
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Back", color = MvBlueLight)
                    }
                } else {
                    Spacer(modifier = Modifier.width(64.dp))
                }

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = MvBlueLight, fontWeight = FontWeight.Bold)) {
                            append("ThinkPal ")
                        }
                        withStyle(SpanStyle(color = MvOrangeAccent, fontWeight = FontWeight.Bold)) {
                            append("AI")
                        }
                    },
                    fontSize = 22.sp
                )

                MeetvaultLogoBadge(size = 38.dp)
            }

            // Hero Copy matching Mockup 2
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = MvTextPrimary, fontWeight = FontWeight.Bold)) {
                            append("Meet, Learn. ")
                        }
                        withStyle(SpanStyle(color = MvOrangeAccent, fontWeight = FontWeight.Bold)) {
                            append("Keep it all.")
                        }
                    },
                    fontSize = 26.sp,
                    lineHeight = 32.sp
                )
                Text(
                    text = "Hi, let's study together!",
                    style = MaterialTheme.typography.titleMedium,
                    color = MvTextSecondary
                )
            }

            // Direct AI Chatbot Launch Bar
            Surface(
                onClick = onOpenChat,
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(MvVioletStart, MvVioletEnd)))
                    .testTag("open_thinkpal_chat_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ask ThinkPal AI Companion",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = "Live streaming Q&A, summaries & exam prep",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                }
            }

            // Card 1 (Blue): Access Meeting Notes
            HubFeatureCard(
                title = "Access Meeting Notes",
                subtitle = "Retrieve and review your saved team & class notes.",
                backgroundColor = MvBluePrimary,
                textColor = Color.White,
                icon = Icons.Rounded.EditNote,
                iconTint = MvOrangeAccent,
                testTag = "hub_access_notes_card",
                onClick = { activeSheet = HubSheet.NOTES_PICKER }
            )

            // Card 2 (Cool Slate): Study Uploaded Notes
            HubFeatureCard(
                title = "Study Uploaded Notes",
                subtitle = "Import PDF, Docs, and files from your phone to start learning.",
                backgroundColor = MvSlateCard,
                textColor = Color.White,
                icon = Icons.Rounded.UploadFile,
                iconTint = MvNavyCanvas,
                testTag = "hub_study_uploaded_card",
                onClick = { activeSheet = HubSheet.UPLOADED_STUDY }
            )

            // Card 3 (Vibrant Orange): Generate AI Notes
            HubFeatureCard(
                title = "Generate AI Notes",
                subtitle = "Let ThinkPal AI create comprehensive study guides on any topic.",
                backgroundColor = MvOrangeAccent,
                textColor = Color.White,
                icon = Icons.Rounded.AutoFixHigh,
                iconTint = Color(0xFFFFF3C4),
                testTag = "hub_generate_notes_card",
                onClick = { activeSheet = HubSheet.GENERATE_NOTES }
            )

            // Card 4 (Dark Slate): Generate Quizzes & Tests
            HubFeatureCard(
                title = "Generate Quizzes & Tests",
                subtitle = "Quiz yourself on what you've learned to test your skills.",
                backgroundColor = MvDarkSlateCard,
                textColor = Color.White,
                icon = Icons.Rounded.Quiz,
                iconTint = MvEmerald,
                testTag = "hub_generate_quiz_card",
                onClick = {
                    viewModel.resetAiQuizGenState()
                    activeSheet = HubSheet.GENERATE_QUIZ
                }
            )

            // Bottom Pill: View Study & Meeting History
            Button(
                onClick = { activeSheet = HubSheet.HISTORY },
                colors = ButtonDefaults.buttonColors(containerColor = MvBluePrimary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("hub_history_button")
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "View Study & Meeting History",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
            }
        }
    }

    if (activeSheet != HubSheet.NONE) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = HubSheet.NONE },
            containerColor = MvSurfaceElevated
        ) {
            when (activeSheet) {
                HubSheet.NOTES_PICKER -> {
                    val notes = (notesState as? UiState.Success)?.data.orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Access Meeting Notes", style = MaterialTheme.typography.titleLarge, color = MvTextPrimary)
                        if (notes.isEmpty()) {
                            Text(
                                "No saved notes yet. Take auto-saved notes in a live meeting or generate an AI study guide.",
                                color = MvTextSecondary
                            )
                        } else {
                            notes.take(10).forEach { note ->
                                Surface(
                                    onClick = {
                                        viewModel.attachStudyContext(
                                            note.title,
                                            "${note.takeaways}\n\n${note.content}"
                                        )
                                        activeSheet = HubSheet.NONE
                                        onOpenChat()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MvCardSlate,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(note.title, style = MaterialTheme.typography.titleSmall, color = MvTextPrimary)
                                        Text(
                                            note.content.ifBlank { note.takeaways },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MvTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                HubSheet.UPLOADED_STUDY -> {
                    val items = (vaultState as? UiState.Success)?.data.orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Study Uploaded Notes", style = MaterialTheme.typography.titleLarge, color = MvTextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    docStudyLauncher.launch(arrayOf("text/*", "application/pdf"))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MvBluePrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Import Doc", color = Color.White)
                            }
                            Button(
                                onClick = {
                                    photoStudyLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MvOrangeAccent),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Study Photo", color = Color.White)
                            }
                        }
                        if (items.isNotEmpty()) {
                            Text("From Cloud Library:", style = MaterialTheme.typography.labelMedium, color = MvTextSecondary)
                            items.take(6).forEach { asset ->
                                Surface(
                                    onClick = {
                                        viewModel.attachStudyContext(asset.title, asset.summaryText)
                                        activeSheet = HubSheet.NONE
                                        onOpenChat()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MvCardSlate,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(asset.title, style = MaterialTheme.typography.titleSmall, color = MvTextPrimary)
                                        Text(
                                            asset.summaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MvTextSecondary,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                HubSheet.GENERATE_NOTES -> {
                    var topicInput by remember { mutableStateOf("") }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Generate AI Study Guide", style = MaterialTheme.typography.titleLarge, color = MvTextPrimary)
                        OutlinedTextField(
                            value = topicInput,
                            onValueChange = { topicInput = it },
                            label = { Text("Topic or Paste Session Notes") },
                            placeholder = { Text("e.g. Distributed Consensus & Raft Basics") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                viewModel.generateStudyGuide(
                                    topicOrSource = topicInput,
                                    titleHint = topicInput.lines().firstOrNull().orEmpty().take(50)
                                )
                            },
                            enabled = topicInput.isNotBlank() && studyGuideState !is UiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = MvOrangeAccent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Generate & Save to Notes", color = Color.White)
                        }

                        val streaming = studyGuideStreaming
                        if (streaming != null) {
                            Surface(shape = RoundedCornerShape(14.dp), color = MvCardSlate) {
                                Text(
                                    text = streaming.ifBlank { "Generating structured study guide..." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MvTextPrimary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            when (val gs = studyGuideState) {
                                is UiState.Loading -> CircularProgressIndicator(color = MvOrangeAccent)
                                is UiState.Error -> Text(gs.message, color = MvRecordingRed)
                                is UiState.Success -> if (gs.data.isNotBlank()) {
                                    Surface(shape = RoundedCornerShape(14.dp), color = MvCardSlate) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MvEmerald, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Saved to Cloud Notes", style = MaterialTheme.typography.labelMedium, color = MvEmerald)
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(gs.data, style = MaterialTheme.typography.bodySmall, color = MvTextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                HubSheet.GENERATE_QUIZ -> {
                    var topic by remember { mutableStateOf("") }
                    var proctored by remember { mutableStateOf(true) }
                    var count by remember { mutableIntStateOf(5) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Generate Quiz with ThinkPal AI", style = MaterialTheme.typography.titleLarge, color = MvTextPrimary)
                        OutlinedTextField(
                            value = topic,
                            onValueChange = { topic = it },
                            label = { Text("Quiz Topic or Source Text") },
                            placeholder = { Text("e.g. Human-Computer Interaction Principles") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Require Webcam Proctoring", color = MvTextPrimary, style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = proctored, onCheckedChange = { proctored = it })
                        }

                        when (val qState = aiQuizGenState) {
                            is UiState.Loading -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(color = MvEmerald, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Generating structured quiz...", color = MvTextSecondary)
                                }
                            }
                            is UiState.Error -> Text(qState.message, color = MvRecordingRed)
                            is UiState.Success -> {
                                Button(
                                    onClick = {
                                        viewModel.generateAndPublishAiQuiz(
                                            topicOrNotes = topic,
                                            questionCount = count,
                                            proctoringRequired = proctored,
                                            timeLimitMinutes = 10L,
                                            onCreated = { created ->
                                                activeSheet = HubSheet.NONE
                                                onStartGeneratedQuiz(created)
                                            }
                                        )
                                    },
                                    enabled = topic.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = MvEmerald),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Generate & Launch Quiz", color = Color.White)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                HubSheet.HISTORY -> {
                    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Text("Study & Meeting History", style = MaterialTheme.typography.titleLarge, color = MvTextPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        if (sessions.isEmpty()) {
                            Text(
                                "Your completed meetings, webinars, and AI study guides will appear here.",
                                color = MvTextSecondary
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(sessions, key = { it.id }) { sess ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MvCardSlate,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text(sess.title, style = MaterialTheme.typography.titleSmall, color = MvTextPrimary)
                                            Text(
                                                "${SessionEventType.fromRaw(sess.eventType).label} • ${formatDuration(sess.durationSeconds)}" +
                                                    if (sess.recordingSaved) " • Recorded" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MvBlueLight
                                            )
                                            if (sess.summarySnippet.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(sess.summarySnippet, style = MaterialTheme.typography.bodySmall, color = MvTextSecondary, maxLines = 2)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HubSheet.NONE -> Unit
            }
        }
    }
}

@Composable
private fun HubFeatureCard(
    title: String,
    subtitle: String,
    backgroundColor: Color,
    textColor: Color,
    icon: ImageVector,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = backgroundColor,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = textColor,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor.copy(alpha = 0.9f)
                )
            }
        }
    }
}

private fun decodeScaledBitmap(context: android.content.Context, uri: Uri): Bitmap? {
    return try {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source)
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        val maxDim = maxOf(raw.width, raw.height)
        if (maxDim <= 1024) raw
        else {
            val scale = 1024f / maxDim
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true
            )
        }
    } catch (_: Exception) {
        null
    }
}
