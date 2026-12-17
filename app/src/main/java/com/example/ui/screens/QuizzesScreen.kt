package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Quiz
import com.example.data.QuizQuestion
import com.example.data.QuizSubmission
import com.example.data.UiState
import com.example.ui.MeetvaultViewModel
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
import com.example.ui.theme.MvWarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizzesScreen(
    viewModel: MeetvaultViewModel,
    onStartQuiz: (Quiz) -> Unit
) {
    val quizzesState by viewModel.myQuizzesState.collectAsStateWithLifecycle()
    val hostSubmissions by viewModel.hostSubmissionsForSelectedQuiz.collectAsStateWithLifecycle()
    val aiQuizGenState by viewModel.aiQuizGenState.collectAsStateWithLifecycle()

    var showCreateAiDialog by remember { mutableStateOf(false) }
    var showCreateManualDialog by remember { mutableStateOf(false) }
    var showJoinQuizDialog by remember { mutableStateOf(false) }
    var gradingQuiz by remember { mutableStateOf<Quiz?>(null) }
    var editingSubmission by remember { mutableStateOf<QuizSubmission?>(null) }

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
                    text = "Quizzes & Proctored Exams",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MvTextPrimary
                )
                Text(
                    text = "Create, conduct, webcam-proctor, and grade live assessments",
                    style = MaterialTheme.typography.bodySmall,
                    color = MvTextSecondary
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.resetAiQuizGenState()
                            showCreateAiDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MvVioletStart),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ai_create_quiz_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AI Quiz", color = Color.White)
                    }
                    Button(
                        onClick = { showCreateManualDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MvOrangeAccent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("manual_create_quiz_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Host Quiz", color = Color.White)
                    }
                    Button(
                        onClick = { showJoinQuizDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MvBluePrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("join_quiz_code_button")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Join", color = Color.White)
                    }
                }
            }

            when (val state = quizzesState) {
                is UiState.Loading -> item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MvEmerald)
                    }
                }
                is UiState.Error -> item {
                    Text(state.message, color = MvRecordingRed)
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
                                    Icon(Icons.Rounded.Quiz, contentDescription = null, tint = MvEmerald, modifier = Modifier.size(38.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("No quizzes yet", style = MaterialTheme.typography.titleMedium, color = MvTextPrimary)
                                    Text(
                                        "Generate an assessment with ThinkPal AI, build a custom host quiz, or join using a quiz code.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MvTextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.data, key = { it.id }) { quiz ->
                            QuizCard(
                                quiz = quiz,
                                isHost = quiz.hostId == viewModel.currentUserId,
                                onTakeQuiz = { onStartQuiz(quiz) },
                                onGradeSubmissions = {
                                    viewModel.selectQuiz(quiz.id)
                                    gradingQuiz = quiz
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateAiDialog) {
        var topic by remember { mutableStateOf("") }
        var proctored by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showCreateAiDialog = false },
            containerColor = MvSurfaceElevated,
            title = { Text("Generate Quiz with ThinkPal AI", color = MvTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Topic or Material") },
                        placeholder = { Text("e.g. Cloud Security & Android Architecture") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Webcam Proctoring", color = MvTextPrimary)
                        Switch(checked = proctored, onCheckedChange = { proctored = it })
                    }
                    when (val gs = aiQuizGenState) {
                        is UiState.Loading -> CircularProgressIndicator(color = MvEmerald, modifier = Modifier.size(24.dp))
                        is UiState.Error -> Text(gs.message, color = MvRecordingRed)
                        else -> Unit
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.generateAndPublishAiQuiz(
                            topicOrNotes = topic,
                            questionCount = 5,
                            proctoringRequired = proctored,
                            timeLimitMinutes = 10L,
                            onCreated = { created ->
                                showCreateAiDialog = false
                                onStartQuiz(created)
                            }
                        )
                    },
                    enabled = topic.isNotBlank() && aiQuizGenState !is UiState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = MvEmerald)
                ) {
                    Text("Create & Start", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateAiDialog = false }) {
                    Text("Cancel", color = MvTextSecondary)
                }
            }
        )
    }

    if (showCreateManualDialog) {
        ManualQuizBuilderDialog(
            onDismiss = { showCreateManualDialog = false },
            onCreate = { title, topic, proctored, questions ->
                showCreateManualDialog = false
                viewModel.createManualQuiz(
                    title = title,
                    topic = topic,
                    proctoringRequired = proctored,
                    timeLimitMinutes = 15L,
                    questions = questions,
                    onCreated = { }
                )
            }
        )
    }

    if (showJoinQuizDialog) {
        JoinCodeDialog(
            title = "Join Quiz by Code",
            label = "Quiz Code (e.g. QZ7M2B)",
            confirmLabel = "Open Quiz",
            onDismiss = { showJoinQuizDialog = false },
            onConfirm = { code ->
                showJoinQuizDialog = false
                viewModel.joinQuizByCode(code, onStartQuiz)
            }
        )
    }

    if (gradingQuiz != null) {
        val quiz = gradingQuiz!!
        ModalBottomSheet(
            onDismissRequest = { gradingQuiz = null },
            containerColor = MvSurfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Submissions & Grading", style = MaterialTheme.typography.titleLarge, color = MvTextPrimary)
                        Text("Code: ${quiz.quizCode} • ${quiz.title}", style = MaterialTheme.typography.bodySmall, color = MvBlueLight)
                    }
                    if (quiz.status == "ACTIVE") {
                        TextButton(onClick = { viewModel.closeQuiz(quiz.id) }) {
                            Text("Close Quiz", color = MvRecordingRed)
                        }
                    }
                }

                if (hostSubmissions.isEmpty()) {
                    Text(
                        "No submissions yet. Share code ${quiz.quizCode} with attendees.",
                        color = MvTextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    hostSubmissions.forEach { sub ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MvCardSlate,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(sub.studentName, style = MaterialTheme.typography.titleSmall, color = MvTextPrimary)
                                    Text(
                                        "${sub.finalScore} / ${sub.maxScore} (${sub.gradeStatus})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (sub.gradeStatus == "GRADED") MvEmerald else MvOrangeAccent
                                    )
                                }
                                Text(
                                    text = if (sub.proctoringActive) {
                                        "Proctored • ${sub.cameraSnapshotsCount} cam checks • ${sub.focusWarnings} focus alerts"
                                    } else {
                                        "Standard mode • ${sub.focusWarnings} focus alerts"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (sub.focusWarnings > 0) MvWarningAmber else MvTextSecondary
                                )
                                if (sub.gradeStatus == "SUBMITTED") {
                                    TextButton(onClick = { editingSubmission = sub }) {
                                        Text("Grade & Publish Feedback", color = MvBlueLight)
                                    }
                                } else if (sub.hostFeedback.isNotBlank()) {
                                    Text("Feedback: ${sub.hostFeedback}", style = MaterialTheme.typography.bodySmall, color = MvTextSecondary)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (editingSubmission != null) {
        val sub = editingSubmission!!
        var scoreInput by remember { mutableStateOf(sub.finalScore.toString()) }
        var feedback by remember { mutableStateOf("Great effort!") }

        AlertDialog(
            onDismissRequest = { editingSubmission = null },
            containerColor = MvSurfaceElevated,
            title = { Text("Grade ${sub.studentName}", color = MvTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Auto-graded score: ${sub.autoScore} / ${sub.maxScore}",
                        color = MvTextSecondary
                    )
                    OutlinedTextField(
                        value = scoreInput,
                        onValueChange = { scoreInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Final Score (0..${sub.maxScore})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = feedback,
                        onValueChange = { feedback = it },
                        label = { Text("Instructor Feedback") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = scoreInput.toLongOrNull() ?: sub.autoScore
                        viewModel.gradeSubmission(
                            quizId = sub.quizId,
                            submissionId = sub.id,
                            finalScore = parsed,
                            maxScore = sub.maxScore,
                            feedback = feedback
                        )
                        editingSubmission = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MvEmerald)
                ) {
                    Text("Publish Grade", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSubmission = null }) {
                    Text("Cancel", color = MvTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun QuizCard(
    quiz: Quiz,
    isHost: Boolean,
    onTakeQuiz: () -> Unit,
    onGradeSubmissions: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MvCardSlate,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(quiz.title, style = MaterialTheme.typography.titleMedium, color = MvTextPrimary)
                    Text(
                        text = "Code ${quiz.quizCode} • ${quiz.questions.size} questions • ${quiz.timeLimitMinutes} min",
                        style = MaterialTheme.typography.bodySmall,
                        color = MvTextSecondary
                    )
                }
                if (quiz.proctoringRequired) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MvEmerald.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MvEmerald, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Proctored", style = MaterialTheme.typography.labelSmall, color = MvEmerald)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (quiz.status == "ACTIVE") {
                    Button(
                        onClick = onTakeQuiz,
                        colors = ButtonDefaults.buttonColors(containerColor = MvBluePrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Start Quiz", color = Color.White)
                    }
                }
                if (isHost) {
                    Button(
                        onClick = onGradeSubmissions,
                        colors = ButtonDefaults.buttonColors(containerColor = MvOrangeAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Grading, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Grade", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualQuizBuilderDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, Boolean, List<QuizQuestion>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var proctored by remember { mutableStateOf(true) }
    var qPrompt by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var correctIdx by remember { mutableIntStateOf(0) }
    val questions = remember { mutableStateListOf<QuizQuestion>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MvSurfaceElevated,
        title = { Text("Create Host Quiz", color = MvTextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Quiz Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Subject / Session") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Webcam Proctoring", color = MvTextPrimary)
                    Switch(checked = proctored, onCheckedChange = { proctored = it })
                }

                Text(
                    text = "Added Questions: ${questions.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MvEmerald,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = qPrompt,
                    onValueChange = { qPrompt = it },
                    label = { Text("Question Prompt") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = optA,
                    onValueChange = { optA = it },
                    label = { Text("Option 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = optB,
                    onValueChange = { optB = it },
                    label = { Text("Option 2") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = optC,
                    onValueChange = { optC = it },
                    label = { Text("Option 3") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        if (qPrompt.isNotBlank() && optA.isNotBlank() && optB.isNotBlank()) {
                            val opts = listOf(optA, optB, optC).filter { it.isNotBlank() }
                            questions.add(
                                QuizQuestion(
                                    prompt = qPrompt.trim(),
                                    options = opts,
                                    correctIndex = correctIdx.toLong().coerceIn(0L, (opts.size - 1).toLong())
                                )
                            )
                            qPrompt = ""
                            optA = ""
                            optB = ""
                            optC = ""
                        }
                    }
                ) {
                    Text("+ Add Question (Option 1 is marked correct)", color = MvBlueLight)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalQuestions = questions.toList().ifEmpty {
                        if (qPrompt.isNotBlank() && optA.isNotBlank() && optB.isNotBlank()) {
                            listOf(
                                QuizQuestion(
                                    prompt = qPrompt.trim(),
                                    options = listOf(optA, optB, optC).filter { it.isNotBlank() },
                                    correctIndex = 0L
                                )
                            )
                        } else emptyList()
                    }
                    if (finalQuestions.isNotEmpty()) {
                        onCreate(
                            title.ifBlank { "Meetvault Assessment" },
                            topic.ifBlank { "General" },
                            proctored,
                            finalQuestions
                        )
                    }
                },
                enabled = questions.isNotEmpty() || (qPrompt.isNotBlank() && optA.isNotBlank() && optB.isNotBlank()),
                colors = ButtonDefaults.buttonColors(containerColor = MvOrangeAccent)
            ) {
                Text("Publish Quiz", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MvTextSecondary)
            }
        }
    )
}
