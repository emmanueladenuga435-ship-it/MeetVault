package com.example.ui.components

import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.MvBlueLight
import com.example.ui.theme.MvBluePrimary
import com.example.ui.theme.MvCardSlate
import com.example.ui.theme.MvEmerald
import com.example.ui.theme.MvOrangeAccent
import com.example.ui.theme.MvRecordingRed
import com.example.ui.theme.MvSurfaceElevated
import com.example.ui.theme.MvTextPrimary
import com.example.ui.theme.MvVioletStart
import com.example.ui.theme.PlusJakartaFamily

@Composable
fun MeetvaultLogoBadge(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val corner = w * 0.24f

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF1D4ED8), MvBluePrimary, Color(0xFF3B82F6))
            ),
            size = Size(w, h),
            cornerRadius = CornerRadius(corner, corner)
        )

        val cx = w / 2f
        val cy = h / 2f
        val orbitR = w * 0.34f

        drawCircle(
            color = MvOrangeAccent.copy(alpha = 0.85f),
            radius = orbitR,
            center = Offset(cx, cy),
            style = Stroke(
                width = w * 0.028f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.06f, w * 0.045f), 0f)
            )
        )

        val nodeOffset = orbitR * 0.72f
        val nodes = listOf(
            Offset(cx - nodeOffset, cy - nodeOffset) to MvOrangeAccent,
            Offset(cx + nodeOffset, cy - nodeOffset) to MvEmerald,
            Offset(cx - nodeOffset, cy + nodeOffset) to MvVioletStart,
            Offset(cx + nodeOffset, cy + nodeOffset) to MvRecordingRed
        )

        nodes.forEach { (pt, _) ->
            drawLine(
                color = Color.White.copy(alpha = 0.9f),
                start = Offset(cx, cy),
                end = pt,
                strokeWidth = w * 0.032f,
                cap = StrokeCap.Round
            )
        }

        nodes.forEach { (pt, color) ->
            drawCircle(color = color, radius = w * 0.095f, center = pt)
            drawCircle(
                color = Color.White,
                radius = w * 0.095f,
                center = pt,
                style = Stroke(width = w * 0.015f)
            )
        }

        // Center white hub
        drawCircle(color = Color.White, radius = w * 0.165f, center = Offset(cx, cy))
        // Stylized camera glyph inside hub
        val camW = w * 0.12f
        val camH = h * 0.10f
        drawRoundRect(
            color = Color(0xFF1E3A8A),
            topLeft = Offset(cx - camW * 0.7f, cy - camH * 0.5f),
            size = Size(camW, camH),
            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
        )
        val lensPath = Path().apply {
            moveTo(cx + camW * 0.36f, cy - camH * 0.25f)
            lineTo(cx + camW * 0.8f, cy - camH * 0.45f)
            lineTo(cx + camW * 0.8f, cy + camH * 0.45f)
            lineTo(cx + camW * 0.36f, cy + camH * 0.25f)
            close()
        }
        drawPath(path = lensPath, color = Color(0xFF1E3A8A))
    }
}

@Composable
fun MeetvaultWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 26.sp
) {
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = MvBlueLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = PlusJakartaFamily
                )
            ) {
                append("Meet")
            }
            withStyle(
                SpanStyle(
                    color = MvOrangeAccent,
                    fontWeight = FontWeight.Bold,
                    fontFamily = PlusJakartaFamily
                )
            ) {
                append("vault")
            }
        },
        fontSize = fontSize,
        modifier = modifier
    )
}

@Composable
fun MeetvaultHeroIllustration(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MvSurfaceElevated,
        tonalElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MvBluePrimary.copy(alpha = 0.22f),
                            MvSurfaceElevated
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top row: Live speaker tile + Cloud Chat bubble
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniParticipantTile(
                        name = "Host",
                        bgColor = MvOrangeAccent,
                        icon = Icons.Rounded.Videocam
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MvBluePrimary.copy(alpha = 0.22f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MvVioletStart,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "ThinkPal AI Ready",
                                style = MaterialTheme.typography.labelMedium,
                                color = MvTextPrimary
                            )
                        }
                    }
                    MiniParticipantTile(
                        name = "Learner",
                        bgColor = MvVioletStart,
                        icon = Icons.Rounded.Person
                    )
                }

                // Middle centerpiece: Auto-save notebook + Quiz verified + Cloud Sync
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusOrb(
                        icon = Icons.Rounded.CheckCircle,
                        tint = MvEmerald,
                        label = "Proctored Quiz"
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MvCardSlate,
                        shadowElevation = 6.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = MvOrangeAccent,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Auto-Save Notes",
                                style = MaterialTheme.typography.labelMedium,
                                color = MvTextPrimary
                            )
                        }
                    }
                    StatusOrb(
                        icon = Icons.Rounded.CloudDone,
                        tint = MvBlueLight,
                        label = "Cloud Vault"
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniParticipantTile(
    name: String,
    bgColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor.copy(alpha = 0.22f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                color = MvTextPrimary
            )
        }
    }
}

@Composable
private fun StatusOrb(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MvTextPrimary
        )
    }
}

@Composable
fun CameraPreviewBox(
    modifier: Modifier = Modifier,
    useFrontCamera: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, useFrontCamera) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var boundProvider: ProcessCameraProvider? = null

        cameraProviderFuture.addListener(
            {
                try {
                    val provider = cameraProviderFuture.get()
                    boundProvider = provider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview)
                } catch (_: Exception) {
                    // Camera may be unavailable on virtual emulator hardware without webcam passthrough
                }
            },
            executor
        )

        onDispose {
            try {
                boundProvider?.unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}
