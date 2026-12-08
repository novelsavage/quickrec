package com.novelsavage.quickrec.assist

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.novelsavage.quickrec.data.QuickRecPrefs
import com.novelsavage.quickrec.data.RecordingFormatters
import com.novelsavage.quickrec.data.RecordingRepository
import com.novelsavage.quickrec.recording.AudioInputMonitor
import com.novelsavage.quickrec.recording.QuickRecForegroundService
import com.novelsavage.quickrec.recording.RecordingState
import com.novelsavage.quickrec.share.ShareHelper
import com.novelsavage.quickrec.ui.components.DotMatrixClock
import com.novelsavage.quickrec.ui.components.ThinHorizontalWaveform
import com.novelsavage.quickrec.ui.theme.ActiveGreen
import com.novelsavage.quickrec.ui.theme.OverlayBlack
import com.novelsavage.quickrec.ui.theme.QuickRecTheme
import com.novelsavage.quickrec.ui.theme.RecordRed
import com.novelsavage.quickrec.ui.theme.TextPrimary
import com.novelsavage.quickrec.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.io.File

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
    val context = LocalContext.current
    val isRecording by RecordingState.isRecording.collectAsState()
    val elapsedMillis by RecordingState.elapsedMillis.collectAsState()
    val amplitudeHistory by RecordingState.amplitudeHistory.collectAsState()
    val activeMicName by RecordingState.activeMicName.collectAsState()
    val activeMicIsExternal by RecordingState.activeMicIsExternal.collectAsState()
    val pendingShare by RecordingState.pendingShareFilePath.collectAsState()
    val availableInputs by AudioInputMonitor.availableInputs.collectAsState()
    val settings by QuickRecPrefs.settings.collectAsState()

    DisposableEffect(Unit) {
        AudioInputMonitor.start(context)
        onDispose {
            AudioInputMonitor.stop(context)
        }
    }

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

    val resolvedMic = AudioInputMonitor.resolveDisplayOption(availableInputs, settings.micPreference)
    val displayMicName = if (isRecording) activeMicName else resolvedMic.name
    val displayMicExternal = if (isRecording) activeMicIsExternal else resolvedMic.isExternal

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
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = OverlayBlack,
            border = BorderStroke(1.dp, Color(0x2EFFFFFF)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (needsMicPermission) {
                    Text(
                        text = "マイクの許可が必要です",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "物理ボタンを押して即録音するため、マイクを許可してください。",
                        color = TextSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismissOverlay,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, Color(0x40FFFFFF)),
                        ) {
                            Text("閉じる", color = TextPrimary)
                        }
                        Button(
                            onClick = onRequestPermission,
                            modifier = Modifier.weight(1.4f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RecordRed,
                                contentColor = TextPrimary,
                            ),
                        ) {
                            Text("マイクを許可")
                        }
                    }
                } else {
                    DotMatrixClock(
                        text = RecordingFormatters.formatMinutesSeconds(elapsedMillis),
                        isActive = isRecording,
                        modifier = Modifier
                            .width(196.dp)
                            .height(44.dp),
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    ThinHorizontalWaveform(
                        samples = amplitudeHistory,
                        isRecording = isRecording,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    if (isRecording) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                onClick = onCancelRecording,
                                shape = CircleShape,
                                color = Color.Transparent,
                                border = BorderStroke(1.dp, Color(0x40FFFFFF)),
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "✕",
                                        color = Color(0xCCFFFFFF),
                                        fontSize = 15.sp,
                                    )
                                }
                            }

                            Button(
                                onClick = onFinishRecording,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RecordRed,
                                    contentColor = TextPrimary,
                                ),
                            ) {
                                Text(
                                    text = "完了",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = onDismissOverlay,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1F1F1F),
                                contentColor = TextPrimary,
                            ),
                        ) {
                            Text("閉じる", fontSize = 13.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (displayMicExternal) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(ActiveGreen),
                            )
                        }
                        Text(
                            text = displayMicName,
                            fontSize = 12.sp,
                            color = if (displayMicExternal) TextPrimary else TextSecondary,
                        )
                    }
                }
            }
        }
    }
}
