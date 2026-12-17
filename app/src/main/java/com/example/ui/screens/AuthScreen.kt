package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.core.onGoogleSignInClicked
import com.example.ui.components.MeetvaultHeroIllustration
import com.example.ui.components.MeetvaultLogoBadge
import com.example.ui.components.MeetvaultWordmark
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

enum class PostSignInIntent {
    HOME,
    JOIN_MEETING,
    THINKPAL_AI
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    onAuthSuccess: (PostSignInIntent) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showExploreSheet by remember { mutableStateOf(false) }

    fun triggerGoogleSignIn(intentAfterAuth: PostSignInIntent) {
        if (isLoading) return
        errorMessage = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess(intentAfterAuth)
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MvNavyCanvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            MeetvaultLogoBadge(size = 76.dp)
            Spacer(modifier = Modifier.height(14.dp))
            MeetvaultWordmark(fontSize = 32.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Meet. Learn. Keep it all.",
                style = MaterialTheme.typography.bodyLarge,
                color = MvTextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))
            MeetvaultHeroIllustration()
            Spacer(modifier = Modifier.height(22.dp))

            if (errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MvRecordingRed.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFCA5A5),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Orange CTA: Get Started or Sign In
            Button(
                onClick = { triggerGoogleSignIn(PostSignInIntent.HOME) },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MvOrangeAccent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("sign_in_primary_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Signing in with Google...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Text(
                        text = "Get Started or Sign In",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Royal Blue CTA: Join a Meeting
            Button(
                onClick = { triggerGoogleSignIn(PostSignInIntent.JOIN_MEETING) },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MvBluePrimary,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("join_meeting_entry_button")
            ) {
                Text(
                    text = "Join a Meeting",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Purple Gradient CTA: ThinkPal AI
            Surface(
                onClick = { triggerGoogleSignIn(PostSignInIntent.THINKPAL_AI) },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(MvVioletStart, MvVioletEnd)
                        )
                    )
                    .testTag("thinkpal_entry_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ThinkPal AI - Ask, Summarize & Learn",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { triggerGoogleSignIn(PostSignInIntent.HOME) },
                    enabled = !isLoading,
                    modifier = Modifier.testTag("register_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = null,
                        tint = MvTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Register", color = MvTextSecondary)
                }

                TextButton(
                    onClick = { showExploreSheet = true },
                    modifier = Modifier.testTag("explore_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = null,
                        tint = MvTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Explore", color = MvTextSecondary)
                }
            }
        }
    }

    if (showExploreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExploreSheet = false },
            containerColor = MvSurfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Inside Meetvault",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MvTextPrimary
                )
                ExploreHighlightRow(
                    icon = Icons.Rounded.Groups,
                    color = MvBluePrimary,
                    title = "Expanded Live Gatherings",
                    subtitle = "Host webinars, seminars, and virtual orientations with session recording."
                )
                ExploreHighlightRow(
                    icon = Icons.Rounded.Videocam,
                    color = MvOrangeAccent,
                    title = "Built-In Auto-Save Notes",
                    subtitle = "Structured note-taking inside every live meeting synced straight to your Vault."
                )
                ExploreHighlightRow(
                    icon = Icons.Rounded.CloudQueue,
                    color = MvEmerald,
                    title = "Cloud Library & Media Vault",
                    subtitle = "Store recordings, slides, PDFs, photos, and audio in one organized space."
                )
                ExploreHighlightRow(
                    icon = Icons.Rounded.Quiz,
                    color = MvVioletStart,
                    title = "Proctored Quizzes & ThinkPal AI",
                    subtitle = "Webcam-monitored assessments, host grading, and Gemini study guides."
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        showExploreSheet = false
                        triggerGoogleSignIn(PostSignInIntent.HOME)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MvOrangeAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Continue with Google Sign-In", color = Color.White)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ExploreHighlightRow(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MvCardSlate
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = color)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MvTextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MvTextSecondary)
            }
        }
    }
}
