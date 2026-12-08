package com.novelsavage.quickrec.assist

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Build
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.novelsavage.quickrec.data.QuickRecPrefs
import com.novelsavage.quickrec.data.RecordingFormatters
import com.novelsavage.quickrec.data.RecordingRepository
import com.novelsavage.quickrec.data.UploadStatus
import com.novelsavage.quickrec.data.WebhookResult
import com.novelsavage.quickrec.data.WebhookUploader
import com.novelsavage.quickrec.recording.AudioInputMonitor
import com.novelsavage.quickrec.recording.QuickRecForegroundService
import com.novelsavage.quickrec.recording.RecordingState
import com.novelsavage.quickrec.share.ShareHelper
import com.novelsavage.quickrec.stt.SpeechTranscriber
import com.novelsavage.quickrec.ui.components.PostRecordAiSheet
import com.novelsavage.quickrec.ui.components.ThinHorizontalWaveform
import com.novelsavage.quickrec.ui.theme.ActiveGreen
import com.novelsavage.quickrec.ui.theme.OverlayBlack
import com.novelsavage.quickrec.ui.theme.QuickRecTheme
import com.novelsavage.quickrec.ui.theme.RecordRed
import com.novelsavage.quickrec.ui.theme.SheetBlack
import com.novelsavage.quickrec.ui.theme.TextPrimary
import com.novelsavage.quickrec.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
                    onDismissOverlay = { dismissCleanly() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent, isNew = true)
    }

    override fun onDestroy() {
        if (isFinishing) {
            RecordingState.clearPostRecordSheet()
        }
        super.onDestroy()
    }

    private fun dismissCleanly() {
        RecordingState.clearPostRecordSheet()
        finishAndRemoveTask()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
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
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isRecording by RecordingState.isRecording.collectAsState()
    val isTranscribing by RecordingState.isTranscribing.collectAsState()
    val elapsedMillis by RecordingState.elapsedMillis.collectAsState()
    val amplitudeHistory by RecordingState.amplitudeHistory.collectAsState()
    val activeMicName by RecordingState.activeMicName.collectAsState()
    val activeMicIsExternal by RecordingState.activeMicIsExternal.collectAsState()
    val activePostItemId by RecordingState.activePostRecordItemId.collectAsState()

    val availableInputs by AudioInputMonitor.availableInputs.collectAsState()
    val settings by QuickRecPrefs.settings.collectAsState()
    val recordings by RecordingRepository.recordings.collectAsState()
    val installedTargets = remember { ShareHelper.getInstalledTargets(context) }

    DisposableEffect(Unit) {
        AudioInputMonitor.start(context)
        onDispose {
            AudioInputMonitor.stop(context)
        }
    }

    var sawWork by remember { mutableStateOf(isRecording || isTranscribing) }
    LaunchedEffect(isRecording, isTranscribing) {
        if (isRecording || isTranscribing) {
            sawWork = true
        }
    }

    LaunchedEffect(isRecording, isTranscribing, sawWork, activePostItemId, needsMicPermission) {
        if (sawWork && !isRecording && !isTranscribing && activePostItemId == null && !needsMicPermission) {
            delay(850L)
            if (!RecordingState.isRecording.value &&
                !RecordingState.isTranscribing.value &&
                RecordingState.activePostRecordItemId.value == null
            ) {
                onDismissOverlay()
            }
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isRetryingStt by remember { mutableStateOf(false) }
    var retryError by remember { mutableStateOf<String?>(null) }
    var localNotice by remember { mutableStateOf<String?>(null) }

    fun stopPlay() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        isPlaying = false
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlay()
        }
    }

    LaunchedEffect(localNotice) {
        if (localNotice != null) {
            delay(2000L)
            localNotice = null
        }
    }

    val postItem = activePostItemId?.let { id -> recordings.firstOrNull { it.id == id } }
    val showFullSheet = needsMicPermission || (postItem != null && !isRecording && !isTranscribing)
    val scrimColor = if (showFullSheet) Color(0x80000000) else Color(0x28000000)
    val resolvedMic = AudioInputMonitor.resolveDisplayOption(availableInputs, settings.micPreference)
    val displayMicName = if (isRecording) activeMicName else resolvedMic.name
    val displayMicExternal = if (isRecording) activeMicIsExternal else resolvedMic.isExternal

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (!isRecording && !isTranscribing) {
                    onDismissOverlay()
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (localNotice != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SheetBlack,
                border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 54.dp, start = 20.dp, end = 20.dp),
            ) {
                Text(
                    text = localNotice.orEmpty(),
                    color = TextPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }

        when {
            needsMicPermission -> {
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
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "マイクの許可が必要です",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "物理ボタンから即録音するためマイクを許可してください。",
                            color = TextSecondary,
                            fontSize = 12.sp,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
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
                    }
                }
            }

            postItem != null && !isRecording && !isTranscribing -> {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = SheetBlack,
                    border = BorderStroke(1.dp, Color(0x2EFFFFFF)),
                ) {
                    Box(modifier = Modifier.navigationBarsPadding()) {
                        PostRecordAiSheet(
                            item = postItem,
                            isPlaying = isPlaying,
                            isRetryingStt = isRetryingStt,
                            retryError = retryError,
                            hasWebhookUrl = settings.webhookUrl.isNotBlank(),
                            installedTargets = installedTargets,
                            onPlayToggle = {
                                if (isPlaying) {
                                    stopPlay()
                                } else {
                                    val player = MediaPlayer()
                                    val ok = runCatching {
                                        player.setDataSource(postItem.filePath)
                                        player.setOnCompletionListener {
                                            runCatching { player.release() }
                                            if (mediaPlayer === player) {
                                                mediaPlayer = null
                                                isPlaying = false
                                            }
                                        }
                                        player.prepare()
                                        player.start()
                                    }
                                    if (ok.isSuccess) {
                                        mediaPlayer = player
                                        isPlaying = true
                                    } else {
                                        runCatching { player.release() }
                                        localNotice = "再生できませんでした"
                                    }
                                }
                            },
                            onCopyText = { text ->
                                ShareHelper.copyTextToClipboard(context, "QuickRec文字起こし", text)
                                localNotice = "テキストをコピーしました"
                            },
                            onRetryEngine = { engine ->
                                isRetryingStt = true
                                retryError = null
                                scope.launch {
                                    val outcome = SpeechTranscriber.transcribeFile(
                                        context = context,
                                        audioFile = File(postItem.filePath),
                                        engine = engine,
                                    )
                                    isRetryingStt = false
                                    if (!outcome.text.isNullOrBlank()) {
                                        RecordingRepository.updateTranscript(
                                            context = context,
                                            id = postItem.id,
                                            text = outcome.text,
                                            engineLabel = outcome.engineLabel,
                                            elapsedMs = outcome.elapsedMs,
                                        )
                                        if (settings.autoCopyTranscript) {
                                            ShareHelper.copyTextToClipboard(
                                                context,
                                                "QuickRec文字起こし",
                                                outcome.text,
                                            )
                                        }
                                        localNotice = "${outcome.engineLabel} (${outcome.elapsedMs}ms)"
                                    } else {
                                        retryError = outcome.error
                                    }
                                }
                            },
                            onSendToApp = { app, mode ->
                                stopPlay()
                                val launched = ShareHelper.sendToTarget(
                                    context = context,
                                    file = File(postItem.filePath),
                                    transcript = postItem.transcript,
                                    mode = mode,
                                    packageName = app.packageName,
                                )
                                if (launched) {
                                    RecordingRepository.updateSharedTarget(context, postItem.id, app.label)
                                    onDismissOverlay()
                                } else {
                                    localNotice = "${app.label} を開けませんでした"
                                }
                            },
                            onSendWebhook = {
                                if (settings.webhookUrl.isBlank()) {
                                    localNotice = "設定から Webhook URL を登録してください"
                                } else {
                                    RecordingRepository.updateUploadStatus(
                                        context,
                                        postItem.id,
                                        UploadStatus.UPLOADING,
                                        "送信中…",
                                    )
                                    scope.launch {
                                        when (
                                            val res = WebhookUploader.upload(
                                                urlString = settings.webhookUrl,
                                                authToken = settings.webhookAuthToken,
                                                fieldName = settings.webhookFieldName,
                                                item = postItem,
                                            )
                                        ) {
                                            is WebhookResult.Success -> {
                                                RecordingRepository.updateUploadStatus(
                                                    context,
                                                    postItem.id,
                                                    UploadStatus.SUCCESS,
                                                    res.message,
                                                )
                                                RecordingRepository.updateSharedTarget(
                                                    context,
                                                    postItem.id,
                                                    "Webhook",
                                                )
                                                localNotice = "Webhook送信完了 (${res.message})"
                                            }

                                            is WebhookResult.Failure -> {
                                                RecordingRepository.updateUploadStatus(
                                                    context,
                                                    postItem.id,
                                                    UploadStatus.ERROR,
                                                    res.message,
                                                )
                                                localNotice = "Webhook失敗: ${res.message}"
                                            }
                                        }
                                    }
                                }
                            },
                            onSendOsShare = { mode ->
                                stopPlay()
                                ShareHelper.sendToTarget(
                                    context = context,
                                    file = File(postItem.filePath),
                                    transcript = postItem.transcript,
                                    mode = mode,
                                    packageName = null,
                                )
                                onDismissOverlay()
                            },
                            onClose = {
                                stopPlay()
                                onDismissOverlay()
                            },
                        )
                    }
                }
            }

            else -> {
                // 画面下部の極小フローティングバー型
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = OverlayBlack,
                        border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                        shadowElevation = 12.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            when {
                                isTranscribing -> {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(TextPrimary),
                                    )
                                    Text(
                                        text = "${settings.sttEngine.label} で文字起こし中…",
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                isRecording -> {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(RecordRed),
                                    )
                                    Text(
                                        text = RecordingFormatters.formatMinutesSeconds(elapsedMillis),
                                        color = TextPrimary,
                                        fontSize = 14.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    ThinHorizontalWaveform(
                                        samples = amplitudeHistory,
                                        isRecording = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp),
                                    )
                                    Surface(
                                        onClick = onCancelRecording,
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        border = BorderStroke(1.dp, Color(0x40FFFFFF)),
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("✕", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                                        }
                                    }
                                    Button(
                                        onClick = onFinishRecording,
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RecordRed,
                                            contentColor = TextPrimary,
                                        ),
                                        modifier = Modifier.height(34.dp),
                                    ) {
                                        Text("完了", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                else -> {
                                    Text(
                                        text = "保存しました",
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Button(
                                        onClick = onDismissOverlay,
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF232323),
                                            contentColor = TextPrimary,
                                        ),
                                        modifier = Modifier.height(32.dp),
                                    ) {
                                        Text("閉じる", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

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
                            fontSize = 11.sp,
                            color = if (displayMicExternal) TextPrimary else TextSecondary,
                        )
                    }
                }
            }
        }
    }
}
