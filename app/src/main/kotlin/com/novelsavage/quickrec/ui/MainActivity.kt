package com.novelsavage.quickrec.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.novelsavage.quickrec.accessibility.EssentialKeyAccessibilityService
import com.novelsavage.quickrec.data.PostRecordAction
import com.novelsavage.quickrec.data.QuickRecPrefs
import com.novelsavage.quickrec.data.RecordingFormatters
import com.novelsavage.quickrec.data.RecordingItem
import com.novelsavage.quickrec.data.RecordingRepository
import com.novelsavage.quickrec.data.UploadStatus
import com.novelsavage.quickrec.data.WebhookResult
import com.novelsavage.quickrec.data.WebhookUploader
import com.novelsavage.quickrec.recording.QuickRecForegroundService
import com.novelsavage.quickrec.recording.RecordingState
import com.novelsavage.quickrec.share.ShareHelper
import com.novelsavage.quickrec.ui.theme.CardMutedSurface
import com.novelsavage.quickrec.ui.theme.CardSurface
import com.novelsavage.quickrec.ui.theme.InfoBlue
import com.novelsavage.quickrec.ui.theme.InfoBlueContainer
import com.novelsavage.quickrec.ui.theme.InkPrimary
import com.novelsavage.quickrec.ui.theme.InkSecondary
import com.novelsavage.quickrec.ui.theme.OutlineHairline
import com.novelsavage.quickrec.ui.theme.PaperBackground
import com.novelsavage.quickrec.ui.theme.QuickRecTheme
import com.novelsavage.quickrec.ui.theme.RecordRed
import com.novelsavage.quickrec.ui.theme.RecordRedContainer
import com.novelsavage.quickrec.ui.theme.RecordRedOnContainer
import com.novelsavage.quickrec.ui.theme.SuccessGreen
import com.novelsavage.quickrec.ui.theme.SuccessGreenContainer
import kotlinx.coroutines.launch
import java.io.File

private const val ADB_DISABLE_CMD =
    "adb shell pm disable-user --user 0 com.nothing.ntessentialspace\n" +
        "adb shell pm disable-user --user 0 com.nothing.ntessentialrecorder"

private const val ADB_ENABLE_CMD =
    "adb shell pm enable com.nothing.ntessentialspace\n" +
        "adb shell pm enable com.nothing.ntessentialrecorder"

class MainActivity : ComponentActivity() {

    private var refreshTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        QuickRecPrefs.ensureLoaded(this)
        RecordingRepository.ensureLoaded(this)

        setContent {
            QuickRecTheme {
                QuickRecHomeScreen(refreshTick = refreshTick)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshTick++
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun QuickRecHomeScreen(refreshTick: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isRecording by RecordingState.isRecording.collectAsState()
    val elapsedMillis by RecordingState.elapsedMillis.collectAsState()
    val amplitude by RecordingState.amplitude.collectAsState()
    val isLearningKey by RecordingState.isLearningKey.collectAsState()
    val accessibilityConnected by RecordingState.accessibilityConnected.collectAsState()
    val pendingShareFilePath by RecordingState.pendingShareFilePath.collectAsState()
    val statusBanner by RecordingState.statusBanner.collectAsState()

    val settings by QuickRecPrefs.settings.collectAsState()
    val recordings by RecordingRepository.recordings.collectAsState()

    var hasMicPermission by remember { mutableStateOf(checkMicPermission(context)) }
    var hasNotificationPermission by remember { mutableStateOf(checkNotificationPermission(context)) }
    var isDefaultAssistant by remember { mutableStateOf(checkDefaultAssistant(context)) }
    var isAccessibilityEnabled by remember {
        mutableStateOf(accessibilityConnected || checkAccessibilityEnabled(context))
    }

    LaunchedEffect(refreshTick, accessibilityConnected) {
        hasMicPermission = checkMicPermission(context)
        hasNotificationPermission = checkNotificationPermission(context)
        isDefaultAssistant = checkDefaultAssistant(context)
        isAccessibilityEnabled = accessibilityConnected || checkAccessibilityEnabled(context)
    }

    LaunchedEffect(pendingShareFilePath) {
        val path = pendingShareFilePath ?: return@LaunchedEffect
        ShareHelper.shareAudio(context, File(path))
        RecordingState.clearShareRequest()
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (!granted) {
            RecordingState.postBanner("マイク権限がないため録音できません")
        } else {
            RecordingState.postBanner("マイク権限を許可しました")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
    }

    val assistantRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        isDefaultAssistant = checkDefaultAssistant(context)
        if (!isDefaultAssistant) {
            RecordingState.postBanner("端末側で「デフォルトのデジタルアシスタント」を確認してください")
        }
    }

    var playingId by remember { mutableStateOf<String?>(null) }
    val mediaPlayerHolder = remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayback() {
        runCatching { mediaPlayerHolder.value?.stop() }
        runCatching { mediaPlayerHolder.value?.release() }
        mediaPlayerHolder.value = null
        playingId = null
    }

    fun togglePlayback(item: RecordingItem) {
        if (playingId == item.id) {
            stopPlayback()
            return
        }
        stopPlayback()
        val file = File(item.filePath)
        if (!file.exists()) {
            RecordingState.postBanner("音声ファイルが見つかりません")
            return
        }
        val player = MediaPlayer()
        val ok = runCatching {
            player.setDataSource(file.absolutePath)
            player.setOnCompletionListener {
                runCatching { player.release() }
                if (mediaPlayerHolder.value === player) {
                    mediaPlayerHolder.value = null
                    playingId = null
                }
            }
            player.prepare()
            player.start()
        }
        if (ok.isSuccess) {
            mediaPlayerHolder.value = player
            playingId = item.id
        } else {
            runCatching { player.release() }
            RecordingState.postBanner("再生できませんでした")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
        }
    }

    var webhookUrlInput by remember(settings.webhookUrl) { mutableStateOf(settings.webhookUrl) }
    var webhookTokenInput by remember(settings.webhookAuthToken) { mutableStateOf(settings.webhookAuthToken) }
    var showAdbCommands by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = PaperBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "QuickRec",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary,
                        )
                        Text(
                            text = "物理ボタン → 即録音 → 任意のAIエージェント",
                            fontSize = 11.sp,
                            color = InkSecondary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PaperBackground,
                    titleContentColor = InkPrimary,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (statusBanner != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardMutedSurface,
                        border = BorderStroke(1.dp, OutlineHairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = statusBanner.orEmpty(),
                                fontSize = 13.sp,
                                color = InkPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { RecordingState.clearBanner() }) {
                                Text("閉じる", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // 1. クイック録音カード
            item {
                RecordActionCard(
                    isRecording = isRecording,
                    elapsedMillis = elapsedMillis,
                    amplitude = amplitude,
                    hasMicPermission = hasMicPermission,
                    postAction = settings.postAction,
                    onStartOrRequest = {
                        if (!hasMicPermission) {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            stopPlayback()
                            QuickRecForegroundService.start(context)
                        }
                    },
                    onStop = { QuickRecForegroundService.stop(context) },
                    onCancel = { QuickRecForegroundService.cancel(context) },
                )
            }

            // 2. セットアップ（トリガー）カード
            item {
                SetupCard(
                    hasMicPermission = hasMicPermission,
                    hasNotificationPermission = hasNotificationPermission,
                    isDefaultAssistant = isDefaultAssistant,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    isLearningKey = isLearningKey,
                    keyBindingLabel = settings.keyBinding?.label,
                    showAdbCommands = showAdbCommands,
                    onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onRequestNotification = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onRequestAssistantRole = {
                        val rm = context.getSystemService(RoleManager::class.java)
                        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                            assistantRoleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT))
                        } else {
                            openVoiceInputSettings(context)
                        }
                    },
                    onOpenVoiceSettings = { openVoiceInputSettings(context) },
                    onOpenAccessibilitySettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    },
                    onToggleKeyLearning = {
                        if (!isAccessibilityEnabled) {
                            RecordingState.postBanner("先に「ユーザー補助」で QuickRec を ON にしてください")
                        } else if (isLearningKey) {
                            RecordingState.cancelKeyLearning()
                        } else {
                            RecordingState.startKeyLearning()
                        }
                    },
                    onClearKeyBinding = {
                        QuickRecPrefs.clearKeyBinding(context)
                        RecordingState.cancelKeyLearning()
                        RecordingState.postBanner("物理キー登録を解除しました")
                    },
                    onToggleAdbCommands = { showAdbCommands = !showAdbCommands },
                    onCopyText = { label, text ->
                        copyToClipboard(context, label, text)
                        RecordingState.postBanner("${label}をクリップボードにコピーしました")
                    },
                )
            }

            // 3. 録音後の渡し先カード
            item {
                DestinationCard(
                    selectedAction = settings.postAction,
                    webhookUrl = webhookUrlInput,
                    webhookToken = webhookTokenInput,
                    onSelectAction = { action ->
                        QuickRecPrefs.savePostAction(context, action)
                    },
                    onWebhookUrlChange = { webhookUrlInput = it },
                    onWebhookTokenChange = { webhookTokenInput = it },
                    onSaveWebhook = {
                        QuickRecPrefs.saveWebhookConfig(
                            context = context,
                            url = webhookUrlInput,
                            authToken = webhookTokenInput,
                        )
                        RecordingState.postBanner("Webhook設定を保存しました")
                    },
                )
            }

            // 4. 録音履歴ヘッダ
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 2.dp, end = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "録音履歴（${recordings.size}件）",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                    )
                    Text(
                        text = ".m4a · Recordings/QuickRec",
                        fontSize = 11.sp,
                        color = InkSecondary,
                    )
                }
            }

            if (recordings.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardSurface),
                        border = BorderStroke(1.dp, OutlineHairline),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "まだ録音はありません。上の赤いボタン、電源ボタン長押し、または登録した物理キーで録音できます。",
                            fontSize = 13.sp,
                            color = InkSecondary,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(recordings, key = { it.id }) { item ->
                    RecordingHistoryRow(
                        item = item,
                        isPlaying = playingId == item.id,
                        hasWebhookUrl = settings.webhookUrl.isNotBlank(),
                        onPlayToggle = { togglePlayback(item) },
                        onShare = {
                            val ok = ShareHelper.shareAudio(context, File(item.filePath))
                            if (!ok) {
                                RecordingState.postBanner("共有シートを開けませんでした")
                            }
                        },
                        onSendWebhook = {
                            val currentSettings = QuickRecPrefs.getSettings(context)
                            if (currentSettings.webhookUrl.isBlank()) {
                                RecordingState.postBanner("先に Webhook URL を入力・保存してください")
                            } else {
                                RecordingRepository.updateUploadStatus(
                                    context,
                                    item.id,
                                    UploadStatus.UPLOADING,
                                    "送信中…",
                                )
                                scope.launch {
                                    when (
                                        val res = WebhookUploader.upload(
                                            urlString = currentSettings.webhookUrl,
                                            authToken = currentSettings.webhookAuthToken,
                                            fieldName = currentSettings.webhookFieldName,
                                            item = item,
                                        )
                                    ) {
                                        is WebhookResult.Success -> {
                                            RecordingRepository.updateUploadStatus(
                                                context,
                                                item.id,
                                                UploadStatus.SUCCESS,
                                                res.message,
                                            )
                                            RecordingState.postBanner("Webhookへ送信しました（${res.message}）")
                                        }

                                        is WebhookResult.Failure -> {
                                            RecordingRepository.updateUploadStatus(
                                                context,
                                                item.id,
                                                UploadStatus.ERROR,
                                                res.message,
                                            )
                                            RecordingState.postBanner("Webhook送信失敗: ${res.message}")
                                        }
                                    }
                                }
                            }
                        },
                        onDelete = {
                            if (playingId == item.id) stopPlayback()
                            RecordingRepository.deleteRecording(context, item.id)
                        },
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun RecordActionCard(
    isRecording: Boolean,
    elapsedMillis: Long,
    amplitude: Float,
    hasMicPermission: Boolean,
    postAction: PostRecordAction,
    onStartOrRequest: () -> Unit,
    onStop: () -> Unit,
    onCancel: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, if (isRecording) RecordRed else OutlineHairline),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            .clip(CircleShape)
                            .background(if (isRecording) RecordRed else InkSecondary),
                    )
                    Text(
                        text = if (isRecording) "録音中" else "待機中",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = if (isRecording) RecordRed else InkPrimary,
                    )
                }
                Text(
                    text = postAction.label,
                    fontSize = 12.sp,
                    color = InkSecondary,
                )
            }

            if (isRecording) {
                Text(
                    text = RecordingFormatters.formatDuration(elapsedMillis),
                    fontSize = 36.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(CardMutedSurface),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = amplitude.coerceIn(0.05f, 1f))
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(RecordRed),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("キャンセル")
                    }
                    Button(
                        onClick = onStop,
                        modifier = Modifier
                            .weight(1.6f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RecordRed,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text("録音停止して渡す", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Button(
                    onClick = onStartOrRequest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RecordRed,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        text = if (hasMicPermission) "今すぐ録音" else "マイクを許可して録音",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupCard(
    hasMicPermission: Boolean,
    hasNotificationPermission: Boolean,
    isDefaultAssistant: Boolean,
    isAccessibilityEnabled: Boolean,
    isLearningKey: Boolean,
    keyBindingLabel: String?,
    showAdbCommands: Boolean,
    onRequestMic: () -> Unit,
    onRequestNotification: () -> Unit,
    onRequestAssistantRole: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleKeyLearning: () -> Unit,
    onClearKeyBinding: () -> Unit,
    onToggleAdbCommands: () -> Unit,
    onCopyText: (String, String) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, OutlineHairline),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "物理ボタン・権限セットアップ",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
            )

            // 権限
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("マイク権限", fontSize = 14.sp, color = InkPrimary)
                    if (hasMicPermission) {
                        StatusPill("許可済み", isOk = true)
                    } else {
                        Button(
                            onClick = onRequestMic,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RecordRed),
                        ) {
                            Text("許可する", fontSize = 12.sp)
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("通知権限（録音中表示）", fontSize = 14.sp, color = InkPrimary)
                        if (hasNotificationPermission) {
                            StatusPill("許可済み", isOk = true)
                        } else {
                            OutlinedButton(
                                onClick = onRequestNotification,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("許可する", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = OutlineHairline)

            // トリガー1: 電源ボタン長押し
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "1. 電源ボタン長押し（デジタルアシスタント）",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = InkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPill(
                        text = if (isDefaultAssistant) "設定済み" else "未設定",
                        isOk = isDefaultAssistant,
                    )
                }
                Text(
                    text = "デフォルトのアシスタントアプリを QuickRec にすると、どの画面からでも電源長押しで即録音できます（設定 → システム → ジェスチャー → 電源ボタン長押し も確認）。",
                    fontSize = 12.sp,
                    color = InkSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRequestAssistantRole,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("アシスタントに指定", fontSize = 12.sp)
                    }
                    TextButton(onClick = onOpenVoiceSettings) {
                        Text("詳細設定を開く", fontSize = 12.sp)
                    }
                }
            }

            HorizontalDivider(color = OutlineHairline)

            // トリガー2: Nothing Phone (3a) Essential Key
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "2. Essential Key / 任意の物理ボタン",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = InkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPill(
                        text = if (isAccessibilityEnabled) "サービスON" else "サービスOFF",
                        isOk = isAccessibilityEnabled,
                    )
                }

                Text(
                    text = "登録中のキー: ${keyBindingLabel ?: "未登録"}",
                    fontSize = 13.sp,
                    color = InkPrimary,
                )

                if (isLearningKey) {
                    Surface(
                        color = RecordRedContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "待機中… いま割り当てたい物理ボタン（Essential Key 等）を1回押してください。",
                            color = RecordRedOnContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenAccessibilitySettings,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("ユーザー補助設定", fontSize = 12.sp)
                    }
                    Button(
                        onClick = onToggleKeyLearning,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLearningKey) InkSecondary else InkPrimary,
                        ),
                    ) {
                        Text(
                            text = if (isLearningKey) "登録キャンセル" else "物理キーを登録",
                            fontSize = 12.sp,
                        )
                    }
                    if (keyBindingLabel != null && !isLearningKey) {
                        TextButton(onClick = onClearKeyBinding) {
                            Text("解除", fontSize = 12.sp, color = RecordRed)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleAdbCommands() }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Nothing Phone (3a) ADB 設定メモ",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = InfoBlue,
                    )
                    Text(
                        text = if (showAdbCommands) "閉じる ▲" else "表示 ▼",
                        fontSize = 12.sp,
                        color = InfoBlue,
                    )
                }

                AnimatedVisibility(visible = showAdbCommands) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Nothing OS 純正の Essential Space 割り込みを止めるには、PC等から以下の ADB コマンドを実行します：",
                            fontSize = 12.sp,
                            color = InkSecondary,
                        )
                        CommandCopyBox(
                            title = "純正無効化コマンド",
                            command = ADB_DISABLE_CMD,
                            onCopy = { onCopyText("ADB無効化コマンド", ADB_DISABLE_CMD) },
                        )
                        CommandCopyBox(
                            title = "元に戻す（復元）コマンド",
                            command = ADB_ENABLE_CMD,
                            onCopy = { onCopyText("ADB復元コマンド", ADB_ENABLE_CMD) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandCopyBox(
    title: String,
    command: String,
    onCopy: () -> Unit,
) {
    Surface(
        color = CardMutedSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
                TextButton(
                    onClick = onCopy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text("コピー", fontSize = 11.sp)
                }
            }
            Text(
                text = command,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = InkPrimary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DestinationCard(
    selectedAction: PostRecordAction,
    webhookUrl: String,
    webhookToken: String,
    onSelectAction: (PostRecordAction) -> Unit,
    onWebhookUrlChange: (String) -> Unit,
    onWebhookTokenChange: (String) -> Unit,
    onSaveWebhook: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, OutlineHairline),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "録音後の渡し先（AIエージェント連携）",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PostRecordAction.entries.forEach { action ->
                    val selected = action == selectedAction
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectAction(action) },
                        label = { Text(action.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = InkPrimary,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }

            Text(
                text = when (selectedAction) {
                    PostRecordAction.SHARE -> "停止直後に Android 共有シートを開き、ChatGPT / Gemini / Claude / Slack 等へ 1 タップで .m4a を渡します。"
                    PostRecordAction.WEBHOOK -> "停止直後に multipart/form-data (file, recorded_at, duration_ms, source) で自動 POST します。"
                    PostRecordAction.SAVE_ONLY -> "アプリ内と Recordings/QuickRec フォルダへ保存のみ行います（あとから履歴で共有可能）。"
                },
                fontSize = 12.sp,
                color = InkSecondary,
            )

            OutlinedTextField(
                value = webhookUrl,
                onValueChange = onWebhookUrlChange,
                label = { Text("Webhook URL（任意）", fontSize = 12.sp) },
                placeholder = { Text("https://example.com/webhook/voice", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = webhookToken,
                onValueChange = onWebhookTokenChange,
                label = { Text("Authorization トークン（任意）", fontSize = 12.sp) },
                placeholder = { Text("未入力可（接頭辞なしは自動で Bearer 付与）", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Button(
                    onClick = onSaveWebhook,
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                ) {
                    Text("Webhook設定を保存", fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun RecordingHistoryRow(
    item: RecordingItem,
    isPlaying: Boolean,
    hasWebhookUrl: Boolean,
    onPlayToggle: () -> Unit,
    onShare: () -> Unit,
    onSendWebhook: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, OutlineHairline),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${RecordingFormatters.formatDateTime(item.createdAtMillis)} · ${RecordingFormatters.formatDuration(item.durationMillis)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = InkPrimary,
                    )
                    Text(
                        text = item.fileName,
                        fontSize = 11.sp,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                UploadBadge(status = item.uploadStatus)
            }

            if (!item.uploadMessage.isNullOrBlank()) {
                Text(
                    text = item.uploadMessage,
                    fontSize = 11.sp,
                    color = if (item.uploadStatus == UploadStatus.ERROR) RecordRed else InkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPlayToggle,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(if (isPlaying) "停止" else "再生", fontSize = 12.sp)
                }

                Button(
                    onClick = onShare,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                ) {
                    Text("共有", fontSize = 12.sp)
                }

                if (hasWebhookUrl || item.uploadStatus != UploadStatus.IDLE) {
                    OutlinedButton(
                        onClick = onSendWebhook,
                        enabled = item.uploadStatus != UploadStatus.UPLOADING,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (item.uploadStatus == UploadStatus.SUCCESS) "再送" else "Webhook",
                            fontSize = 12.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                TextButton(onClick = onDelete) {
                    Text("削除", fontSize = 12.sp, color = RecordRed)
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    isOk: Boolean,
) {
    Surface(
        color = if (isOk) SuccessGreenContainer else CardMutedSurface,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isOk) SuccessGreen else InkSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun UploadBadge(status: UploadStatus) {
    val (bg, fg) = when (status) {
        UploadStatus.IDLE -> CardMutedSurface to InkSecondary
        UploadStatus.UPLOADING -> InfoBlueContainer to InfoBlue
        UploadStatus.SUCCESS -> SuccessGreenContainer to SuccessGreen
        UploadStatus.ERROR -> RecordRedContainer to RecordRedOnContainer
    }
    Surface(color = bg, shape = RoundedCornerShape(999.dp)) {
        Text(
            text = status.label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

private fun checkMicPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED
}

private fun checkNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun checkDefaultAssistant(context: Context): Boolean {
    val rm = context.getSystemService(RoleManager::class.java) ?: return false
    return rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)
}

private fun checkAccessibilityEnabled(context: Context): Boolean {
    val expected = ComponentName(context, EssentialKeyAccessibilityService::class.java)
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    return enabledServices.split(':').any { raw ->
        ComponentName.unflattenFromString(raw) == expected ||
            raw.equals(expected.flattenToString(), ignoreCase = true) ||
            raw.equals(expected.flattenToShortString(), ignoreCase = true)
    }
}

private fun openVoiceInputSettings(context: Context) {
    val primary = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
    val fallback = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
    runCatching { context.startActivity(primary) }
        .onFailure { runCatching { context.startActivity(fallback) } }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
