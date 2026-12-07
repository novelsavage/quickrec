package com.novelsavage.quickrec.assist

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.novelsavage.quickrec.data.QuickRecPrefs
import com.novelsavage.quickrec.data.RecordingFormatters
import com.novelsavage.quickrec.data.RecordingRepository
import com.novelsavage.quickrec.recording.QuickRecForegroundService
import com.novelsavage.quickrec.recording.RecordingState
import com.novelsavage.quickrec.share.ShareHelper
import com.novelsavage.quickrec.ui.theme.OverlaySheetSurface
import com.novelsavage.quickrec.ui.theme.OverlayTextPrimary
import com.novelsavage.quickrec.ui.theme.OverlayTextSecondary
import com.novelsavage.quickrec.ui.theme.QuickRecTheme
import com.novelsavage.quickrec.ui.theme.RecordRed
import com.novelsavage.quickrec.ui.theme.SuccessGreen
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs

class AssistRecordActivity : ComponentActivity() {

    private var needsMicPermission by mutableStateOf(false)

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            needsMicPermission = false
            QuickRecForegroundService.start(this)
        } else {
            needsMicPermission = true
            RecordingState.postBanner("マイク権限が拒否されたため録音できません")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        QuickRecPrefs.ensureLoaded(this)
        RecordingRepository.ensureLoaded(this)

        handleIncomingIntent(intent, isNew = false)

        setContent {
            QuickRecTheme {
                AssistOverlayContent(
                    needsMicPermission = needsMicPermission,
                    onRequestPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onFinishRecording = { QuickRecForegroundService.stop(this) },
                    onCancelRecording = { QuickRecForegroundService.cancel(this) },
                    onDismissOverlay = { finish() },
                    onOpenShare = { path ->
                        ShareHelper.shareAudio(this, File(path))
                        RecordingState.clearShareRequest()
                        finish()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent, isNew = true)
    }

    private fun handleIncomingIntent(intent: Intent?, isNew: Boolean) {
        if (RecordingState.isRecording.value) {
            if (isNew) {
                QuickRecForegroundService.stop(this)
            }
            return
        }
        val autoStart = intent?.action == Intent.ACTION_ASSIST ||
            intent?.getBooleanExtra(EXTRA_AUTO_START, true) != false
        if (!autoStart) return

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasMic) {
            needsMicPermission = false
            QuickRecForegroundService.start(this)
        } else {
            needsMicPermission = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    companion object {
        const val EXTRA_AUTO_START = "extra_auto_start"
        const val EXTRA_TRIGGER_SOURCE = "extra_trigger_source"
    }
}

@Composable
private fun AssistOverlayContent(
    needsMicPermission: Boolean,
    onRequestPermission: () -> Unit,
    onFinishRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onDismissOverlay: () -> Unit,
    onOpenShare: (String) -> Unit,
) {
    val isRecording by RecordingState.isRecording.collectAsState()
    val elapsedMillis by RecordingState.elapsedMillis.collectAsState()
    val amplitude by RecordingState.amplitude.collectAsState()
    val pendingShare by RecordingState.pendingShareFilePath.collectAsState()
    val statusBanner by RecordingState.statusBanner.collectAsState()
    val settings by QuickRecPrefs.settings.collectAsState()

    var sawRecording by remember { mutableStateOf(isRecording) }
    LaunchedEffect(isRecording) {
        if (isRecording) {
            sawRecording = true
        }
    }

    LaunchedEffect(pendingShare) {
        val path = pendingShare ?: return@LaunchedEffect
        onOpenShare(path)
    }

    LaunchedEffect(isRecording, sawRecording, pendingShare) {
        if (sawRecording && !isRecording && pendingShare == null) {
            delay(950L)
            if (RecordingState.pendingShareFilePath.value == null && !RecordingState.isRecording.value) {
                onDismissOverlay()
            }
        }
    }

    val pulse = rememberInfiniteTransition(label = "rec_dot")
    val dotAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "rec_dot_alpha",
    )

    val dotColor by animateColorAsState(
        targetValue = if (isRecording) RecordRed else SuccessGreen,
        label = "status_dot",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (!isRecording) {
                    onDismissOverlay()
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(28.dp),
            color = OverlaySheetSurface,
            tonalElevation = 8.dp,
            shadowElevation = 16.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .alpha(if (isRecording) dotAlpha else 1f)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = when {
                                needsMicPermission -> "マイク権限が必要です"
                                isRecording -> "QuickRec 録音中"
                                else -> "録音完了"
                            },
                            color = OverlayTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Text(
                        text = settings.postAction.label,
                        color = OverlayTextSecondary,
                        fontSize = 12.sp,
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (needsMicPermission) {
                    Text(
                        text = "ボタンを押した瞬間に録音するため、マイクの使用を許可してください。",
                        color = OverlayTextSecondary,
                        fontSize = 14.sp,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismissOverlay,
                            modifier = Modifier.weight(1f),
                            border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                                brush = SolidColor(Color(0xFF44453E)),
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = OverlayTextPrimary),
                        ) {
                            Text("閉じる")
                        }
                        Button(
                            onClick = onRequestPermission,
                            modifier = Modifier.weight(1.4f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RecordRed,
                                contentColor = Color.White,
                            ),
                        ) {
                            Text("マイクを許可")
                        }
                    }
                } else {
                    Text(
                        text = RecordingFormatters.formatDuration(elapsedMillis),
                        color = OverlayTextPrimary,
                        fontSize = 44.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    AudioLevelBars(
                        amplitude = amplitude,
                        isRecording = isRecording,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (isRecording) {
                            settings.postAction.overlayHint
                        } else {
                            statusBanner ?: "処理しています…"
                        },
                        color = OverlayTextSecondary,
                        fontSize = 13.sp,
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (isRecording) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = onCancelRecording,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                                    brush = SolidColor(Color(0xFF474842)),
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = OverlayTextPrimary,
                                ),
                            ) {
                                Text("キャンセル", fontSize = 14.sp)
                            }

                            Button(
                                onClick = onFinishRecording,
                                modifier = Modifier
                                    .weight(1.7f)
                                    .height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RecordRed,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Text(
                                    text = "完了して渡す",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = onDismissOverlay,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF2D2E29),
                                contentColor = OverlayTextPrimary,
                            ),
                        ) {
                            Text("閉じる")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioLevelBars(
    amplitude: Float,
    isRecording: Boolean,
    modifier: Modifier = Modifier,
) {
    val barCount = 21
    val center = barCount / 2
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until barCount) {
            val distance = abs(i - center).toFloat() / center.toFloat()
            val envelope = 1f - (distance * 0.65f)
            val baseHeight = 0.16f + (if (isRecording) amplitude * envelope * 0.84f else 0f)
            val barColor = if (isRecording && baseHeight > 0.28f) RecordRed else Color(0xFF494A43)
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height((32.dp * baseHeight.coerceIn(0.14f, 1f)))
                    .clip(RoundedCornerShape(3.dp))
                    .background(barColor),
            )
        }
    }
}
