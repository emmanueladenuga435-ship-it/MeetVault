package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Quiz
import com.example.ui.MeetvaultViewModel
import com.example.ui.components.CameraPreviewBox
import com.example.ui.formatDuration
import com.example.ui.theme.MvBluePrimary
import com.example.ui.theme.MvCardSlate
import com.example.ui.theme.MvEmerald
import com.example.ui.theme.MvNavyCanvas
import com.example.ui.theme.MvOrangeAccent
import com.example.ui.theme.MvRecordingRed
import com.example.ui.theme.MvSurfaceElevated
import com.example.ui.theme.MvTextPrimary
import com.example.ui.theme.MvTextSecondary
import com.example.ui.theme.MvWarningAmber
import kotlinx.coroutines.delay

@Composable
fun ProctoredQuizScreen(
    quiz: Quiz,
    viewModel: MeetvaultViewModel,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var proctoringAccepted by remember { mutableStateOf(!quiz.proctoringRequired) }
    var currentQuestionIdx by remember { mutableIntStateOf(0) }
    val selectedAnswers = remember { mutableStateMapOf<Int, Long>() }
    var remainingSeconds by remember { mutableLongStateOf(quiz.timeLimitMinutes * 60L) }
    var focusWarnings by remember { mutableLongStateOf(0L) }
    var cameraCheckpoints by remember { mutableLongStateOf(0L) }
    var completedScore by remember { mutableStateOf<Pair<Long, Long>?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
        proctoringAccepted = true
    }

    BackHandler(onBack = onExit)

    // Lifecycle focus monitor while exam is active
    DisposableEffect(lifecycleOwner, proctoringAccepted, completedScore) {
        val observer = LifecycleEventObserver { _, event ->
            if (proctoringAccepted && completedScore == null && event == Lifecycle.Event.ON_PAUSE) {
                focusWarnings += 1L
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Exam countdown & periodic proctoring checkpoint counter
    LaunchedEffect(proctoringAccepted, completedScore) {
        if (!proctoringAccepted || completedScore != null) return@LaunchedEffect
        var tick = 0
        while (remainingSeconds > 0 && completedScore == null) {
            delay(1000L)
            remainingSeconds -= 1L
            tick += 1
            if (cameraGranted && tick % 15 == 0) {
                cameraCheckpoints += 1L
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MvNavyCanvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onExit) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Exit quiz",
                    tint = MvTextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(quiz.title, style = MaterialTheme.typography.titleMedium, color = MvTextPrimary)
                Text(
                    text = "Time left: ${formatDuration(remainingSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (remainingSeconds < 60) MvRecordingRed else MvOrangeAccent
                )
            }
            if (proctoringAccepted && quiz.proctoringRequired && cameraGranted && completedScore == null) {
                // Live Front-Camera Proctoring Monitor
                Box(
                    modifier = Modifier
                        .size(width = 76.dp, height = 96.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MvCardSlate)
                ) {
                    CameraPreviewBox(
                        modifier = Modifier.fillMaxSize(),
                        useFrontCamera = true
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MvEmerald)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PROCTOR", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!proctoringAccepted) {
            // Proctoring Disclosure Gate
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MvSurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = MvEmerald, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Webcam Proctoring Check", style = MaterialTheme.typography.titleLarge, color = MvTextPrimary)
                    }
                    Text(
                        text = "This assessment uses front-camera monitoring and focus checks to verify academic integrity. Switching away from Meetvault logs a focus alert for your host.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MvTextSecondary
                    )
                    Button(
                        onClick = {
                            if (cameraGranted) {
                                proctoringAccepted = true
                            } else {
                                cameraLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MvEmerald),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("start_proctored_exam_button")
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (cameraGranted) "Begin Proctored Assessment" else "Enable Camera & Begin",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else if (completedScore != null) {
            val (score, max) = completedScore!!
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MvSurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MvEmerald, modifier = Modifier.size(56.dp))
                    Text("Assessment Submitted!", style = MaterialTheme.typography.headlineSmall, color = MvTextPrimary)
                    Text(
                        text = "Auto-Graded Score: $score / $max",
                        style = MaterialTheme.typography.titleLarge,
                        color = MvOrangeAccent
                    )
                    Text(
                        text = "Integrity Log: $cameraCheckpoints camera checkpoints • $focusWarnings focus alerts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MvTextSecondary
                    )
                    Button(
                        onClick = onExit,
                        colors = ButtonDefaults.buttonColors(containerColor = MvBluePrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Back to Quizzes", color = Color.White)
                    }
                }
            }
        } else {
            val questions = quiz.questions
            val q = questions.getOrNull(currentQuestionIdx)
            val progress = (currentQuestionIdx + 1).toFloat() / questions.size.coerceAtLeast(1).toFloat()

            if (focusWarnings > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MvWarningAmber.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MvWarningAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Focus alert logged ($focusWarnings). Keep Meetvault in the foreground.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MvWarningAmber
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = MvEmerald,
                trackColor = MvCardSlate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (q != null) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Question ${currentQuestionIdx + 1} of ${questions.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MvBluePrimary
                    )
                    Text(
                        text = q.prompt,
                        style = MaterialTheme.typography.titleLarge,
                        color = MvTextPrimary
                    )

                    q.options.forEachIndexed { optIdx, optionText ->
                        val isSelected = selectedAnswers[currentQuestionIdx] == optIdx.toLong()
                        Surface(
                            onClick = { selectedAnswers[currentQuestionIdx] = optIdx.toLong() },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MvBluePrimary.copy(alpha = 0.25f) else MvCardSlate,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedAnswers[currentQuestionIdx] = optIdx.toLong() },
                                    colors = RadioButtonDefaults.colors(selectedColor = MvOrangeAccent)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(optionText, style = MaterialTheme.typography.bodyLarge, color = MvTextPrimary)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (currentQuestionIdx > 0) {
                        Button(
                            onClick = { currentQuestionIdx -= 1 },
                            colors = ButtonDefaults.buttonColors(containerColor = MvCardSlate),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Previous", color = MvTextPrimary)
                        }
                    }

                    val isLast = currentQuestionIdx == questions.lastIndex
                    Button(
                        onClick = {
                            if (!isLast) {
                                currentQuestionIdx += 1
                            } else {
                                val answersList = questions.indices.map { idx ->
                                    selectedAnswers[idx] ?: -1L
                                }
                                viewModel.submitQuizAttempt(
                                    quiz = quiz,
                                    selectedAnswers = answersList,
                                    proctoringActive = quiz.proctoringRequired && cameraGranted,
                                    focusWarnings = focusWarnings,
                                    cameraSnapshotsCount = cameraCheckpoints + (if (cameraGranted) 1L else 0L),
                                    onSubmitted = { autoScore, maxScore ->
                                        completedScore = autoScore to maxScore
                                    }
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLast) MvEmerald else MvBluePrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quiz_next_submit_button")
                    ) {
                        Text(if (isLast) "Submit Exam" else "Next Question", color = Color.White)
                    }
                }
            }
        }
    }
}
