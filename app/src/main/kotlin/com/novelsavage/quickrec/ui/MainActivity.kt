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
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.novelsavage.quickrec.data.MicPreference
import com.novelsavage.quickrec.data.PostRecordAction
import com.novelsavage.quickrec.data.QuickRecPrefs
import com.novelsavage.quickrec.data.RecordingFormatters
import com.novelsavage.quickrec.data.RecordingItem
import com.novelsavage.quickrec.data.RecordingRepository
import com.novelsavage.quickrec.data.UploadStatus
import com.novelsavage.quickrec.data.WebhookResult
import com.novelsavage.quickrec.data.WebhookUploader
import com.novelsavage.quickrec.recording.AudioInputMonitor
import com.novelsavage.quickrec.recording.QuickRecForegroundService
import com.novelsavage.quickrec.recording.RecordingState
import com.novelsavage.quickrec.share.ShareHelper
import com.novelsavage.quickrec.ui.components.DotMatrixClock
import com.novelsavage.quickrec.ui.components.GearIcon
import com.novelsavage.quickrec.ui.components.MicQuickRow
import com.novelsavage.quickrec.ui.components.RecordTriggerButton
import com.novelsavage.quickrec.ui.components.ThinHorizontalWaveform
import com.novelsavage.quickrec.ui.components.TwoLineMenuIcon
import com.novelsavage.quickrec.ui.theme.ActiveGreen
import com.novelsavage.quickrec.ui.theme.ActiveGreenMuted
import com.novelsavage.quickrec.ui.theme.BorderSubtle
import com.novelsavage.quickrec.ui.theme.PureBlack
import com.novelsavage.quickrec.ui.theme.QuickRecTheme
import com.novelsavage.quickrec.ui.theme.RecordRed
import com.novelsavage.quickrec.ui.theme.RecordRedMuted
import com.novelsavage.quickrec.ui.theme.SheetBlack
import com.novelsavage.quickrec.ui.theme.SurfaceMuted
import com.novelsavage.quickrec.ui.theme.TextPrimary
import com.novelsavage.quickrec.ui.theme.TextSecondary
import kotlinx.coroutines.delay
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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickRecHomeScreen(refreshTick: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isRecording by RecordingState.isRecording.collectAsState()
    val elapsedMillis by RecordingState.elapsedMillis.collectAsState()
    val amplitudeHistory by RecordingState.amplitudeHistory.collectAsState()
    val activeMicName by RecordingState.activeMicName.collectAsState()
    val activeMicIsExternal by RecordingState.activeMicIsExternal.collectAsState()
    val isLearningKey by RecordingState.isLearningKey.collectAsState()
    val accessibilityConnected by RecordingState.accessibilityConnected.collectAsState()
    val pendingShareFilePath by RecordingState.pendingShareFilePath.collectAsState()
    val statusBanner by RecordingState.statusBanner.collectAsState()

    val availableInputs by AudioInputMonitor.availableInputs.collectAsState()
    val settings by QuickRecPrefs.settings.collectAsState()
    val recordings by RecordingRepository.recordings.collectAsState()

    var hasMicPermission by remember { mutableStateOf(checkMicPermission(context)) }
    var hasNotificationPermission by remember { mutableStateOf(checkNotificationPermission(context)) }
    var hasBluetoothPermission by remember { mutableStateOf(checkBluetoothPermission(context)) }
    var isDefaultAssistant by remember { mutableStateOf(checkDefaultAssistant(context)) }
    var isAccessibilityEnabled by remember {
        mutableStateOf(accessibilityConnected || checkAccessibilityEnabled(context))
    }

    var showHistorySheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var startAfterMicPermission by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        AudioInputMonitor.start(context)
        onDispose {
            AudioInputMonitor.stop(context)
        }
    }

    LaunchedEffect(refreshTick, accessibilityConnected) {
        hasMicPermission = checkMicPermission(context)
        hasNotificationPermission = checkNotificationPermission(context)
        hasBluetoothPermission = checkBluetoothPermission(context)
        isDefaultAssistant = checkDefaultAssistant(context)
        isAccessibilityEnabled = accessibilityConnected || checkAccessibilityEnabled(context)
        AudioInputMonitor.refresh(context)
    }

    LaunchedEffect(pendingShareFilePath) {
        val path = pendingShareFilePath ?: return@LaunchedEffect
        ShareHelper.shareAudio(context, File(path))
        RecordingState.clearShareRequest()
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2500L)
            RecordingState.clearBanner()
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

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (!granted) {
            startAfterMicPermission = false
            RecordingState.postBanner("マイク権限がないため録音できません")
        } else if (startAfterMicPermission) {
            startAfterMicPermission = false
            stopPlayback()
            QuickRecForegroundService.start(context)
        } else {
            RecordingState.postBanner("マイク権限を許可しました")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasBluetoothPermission = granted
        AudioInputMonitor.refresh(context)
        if (granted) {
            RecordingState.postBanner("Bluetooth接続権限を許可しました")
        }
    }

    val assistantRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        isDefaultAssistant = checkDefaultAssistant(context)
        if (!isDefaultAssistant) {
            RecordingState.postBanner("端末側の「デフォルトのデジタルアシスタント」を確認してください")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            // トップバー: 左 ＝（履歴） / 中央 QuickRec / 右 ⚙（設定）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { showHistorySheet = true },
                    contentAlignment = Alignment.Center,
                ) {
                    TwoLineMenuIcon()
                }

                Text(
                    text = "QuickRec",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                )

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { showSettingsSheet = true },
                    contentAlignment = Alignment.Center,
                ) {
                    GearIcon()
                    if (!hasMicPermission) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 7.dp, end = 7.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(RecordRed),
                        )
                    }
                }
            }

            // 広い黒余白の中央に 3 要素（時計 / 水平ライン波形 / 赤録音ボタン）
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                DotMatrixClock(
                    text = RecordingFormatters.formatMinutesSeconds(elapsedMillis),
                    isActive = isRecording,
                    modifier = Modifier
                        .width(204.dp)
                        .height(50.dp),
                )

                Spacer(modifier = Modifier.height(36.dp))

                ThinHorizontalWaveform(
                    samples = amplitudeHistory,
                    isRecording = isRecording,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                )

                Spacer(modifier = Modifier.height(36.dp))

                RecordTriggerButton(
                    isRecording = isRecording,
                    onToggle = {
                        if (isRecording) {
                            QuickRecForegroundService.stop(context)
                        } else if (!hasMicPermission) {
                            startAfterMicPermission = true
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            stopPlayback()
                            QuickRecForegroundService.start(context)
                        }
                    },
                    onCancel = { QuickRecForegroundService.cancel(context) },
                )
            }

            // 最下部: マイク表示・切替 1 行のみ
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp, start = 16.dp, end = 16.dp),
            ) {
                MicQuickRow(
                    availableInputs = availableInputs,
                    selectedPref = settings.micPreference,
                    activeMicName = activeMicName,
                    activeMicIsExternal = activeMicIsExternal,
                    isRecording = isRecording,
                    onSelectPref = { pref ->
                        if (pref == MicPreference.BLUETOOTH &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            !hasBluetoothPermission
                        ) {
                            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                        QuickRecPrefs.saveMicPreference(context, pref)
                    },
                )
            }
        }

        // トースト表示（上部バー直下）
        AnimatedVisibility(
            visible = statusBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 20.dp, end = 20.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SheetBlack,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.clickable { RecordingState.clearBanner() },
            ) {
                Text(
                    text = statusBanner.orEmpty(),
                    color = TextPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }

    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = SheetBlack,
            contentColor = TextPrimary,
            scrimColor = Color(0xBF000000),
        ) {
            HistorySheetContent(
                recordings = recordings,
                playingId = playingId,
                hasWebhookUrl = settings.webhookUrl.isNotBlank(),
                onPlayToggle = { togglePlayback(it) },
                onShare = { item ->
                    val ok = ShareHelper.shareAudio(context, File(item.filePath))
                    if (!ok) {
                        RecordingState.postBanner("共有シートを開けませんでした")
                    }
                },
                onSendWebhook = { item ->
                    val currentSettings = QuickRecPrefs.getSettings(context)
                    if (currentSettings.webhookUrl.isBlank()) {
                        RecordingState.postBanner("設定から Webhook URL を保存してください")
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
                                    RecordingState.postBanner("Webhook送信完了（${res.message}）")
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
                onDelete = { item ->
                    if (playingId == item.id) stopPlayback()
                    RecordingRepository.deleteRecording(context, item.id)
                },
                onClose = { showHistorySheet = false },
            )
        }
    }

    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = SheetBlack,
            contentColor = TextPrimary,
            scrimColor = Color(0xBF000000),
        ) {
            SettingsSheetContent(
                settings = settings,
                hasMicPermission = hasMicPermission,
                hasNotificationPermission = hasNotificationPermission,
                hasBluetoothPermission = hasBluetoothPermission,
                isDefaultAssistant = isDefaultAssistant,
                isAccessibilityEnabled = isAccessibilityEnabled,
                isLearningKey = isLearningKey,
                onSelectAction = { QuickRecPrefs.savePostAction(context, it) },
                onSaveWebhook = { url, token ->
                    QuickRecPrefs.saveWebhookConfig(context, url, token)
                    RecordingState.postBanner("Webhook設定を保存しました")
                },
                onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                onRequestNotification = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onRequestBluetooth = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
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
                onCopyText = { label, text ->
                    copyToClipboard(context, label, text)
                    RecordingState.postBanner("${label}をコピーしました")
                },
                onClose = { showSettingsSheet = false },
            )
        }
    }
}

@Composable
private fun HistorySheetContent(
    recordings: List<RecordingItem>,
    playingId: String?,
    hasWebhookUrl: Boolean,
    onPlayToggle: (RecordingItem) -> Unit,
    onShare: (RecordingItem) -> Unit,
    onSendWebhook: (RecordingItem) -> Unit,
    onDelete: (RecordingItem) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "録音履歴（${recordings.size}件）",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )
            TextButton(onClick = onClose) {
                Text("閉じる", fontSize = 13.sp, color = TextSecondary)
            }
        }

        if (recordings.isEmpty()) {
            Text(
                text = "まだ録音はありません。中央の赤いボタン、電源長押し、または Essential Key で録音できます。",
                fontSize = 13.sp,
                color = TextSecondary,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(recordings, key = { it.id }) { item ->
                    Surface(
                        color = SurfaceMuted,
                        border = BorderStroke(1.dp, BorderSubtle),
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
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = "${item.micName} · ${item.fileName}",
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                UploadStatusChip(item.uploadStatus)
                            }

                            if (!item.uploadMessage.isNullOrBlank()) {
                                Text(
                                    text = item.uploadMessage,
                                    fontSize = 11.sp,
                                    color = if (item.uploadStatus == UploadStatus.ERROR) RecordRed else TextSecondary,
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
                                    onClick = { onPlayToggle(item) },
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = if (playingId == item.id) "停止" else "再生",
                                        fontSize = 12.sp,
                                        color = TextPrimary,
                                    )
                                }

                                Button(
                                    onClick = { onShare(item) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TextPrimary,
                                        contentColor = PureBlack,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    Text("共有", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }

                                if (hasWebhookUrl || item.uploadStatus != UploadStatus.IDLE) {
                                    OutlinedButton(
                                        onClick = { onSendWebhook(item) },
                                        enabled = item.uploadStatus != UploadStatus.UPLOADING,
                                        border = BorderStroke(1.dp, BorderSubtle),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = if (item.uploadStatus == UploadStatus.SUCCESS) "再送" else "Webhook",
                                            fontSize = 12.sp,
                                            color = TextPrimary,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                TextButton(onClick = { onDelete(item) }) {
                                    Text("削除", fontSize = 12.sp, color = RecordRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSheetContent(
    settings: com.novelsavage.quickrec.data.QuickRecSettings,
    hasMicPermission: Boolean,
    hasNotificationPermission: Boolean,
    hasBluetoothPermission: Boolean,
    isDefaultAssistant: Boolean,
    isAccessibilityEnabled: Boolean,
    isLearningKey: Boolean,
    onSelectAction: (PostRecordAction) -> Unit,
    onSaveWebhook: (String, String) -> Unit,
    onRequestMic: () -> Unit,
    onRequestNotification: () -> Unit,
    onRequestBluetooth: () -> Unit,
    onRequestAssistantRole: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleKeyLearning: () -> Unit,
    onClearKeyBinding: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    var webhookUrlInput by remember(settings.webhookUrl) { mutableStateOf(settings.webhookUrl) }
    var webhookTokenInput by remember(settings.webhookAuthToken) { mutableStateOf(settings.webhookAuthToken) }
    var showAdb by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "設定",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )
            TextButton(onClick = onClose) {
                Text("閉じる", fontSize = 13.sp, color = TextSecondary)
            }
        }

        // 1. 録音後の渡し先
        Surface(
            color = SurfaceMuted,
            border = BorderStroke(1.dp, BorderSubtle),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("録音後の渡し先", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PostRecordAction.entries.forEach { action ->
                        val selected = action == settings.postAction
                        val shortLabel = when (action) {
                            PostRecordAction.SHARE -> "共有"
                            PostRecordAction.WEBHOOK -> "Webhook"
                            PostRecordAction.SAVE_ONLY -> "保存のみ"
                        }
                        Surface(
                            onClick = { onSelectAction(action) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) TextPrimary else PureBlack,
                            border = BorderStroke(1.dp, if (selected) TextPrimary else BorderSubtle),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = shortLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) PureBlack else TextSecondary,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = settings.postAction.label,
                    fontSize = 11.sp,
                    color = TextSecondary,
                )

                val textFieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TextPrimary,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = TextSecondary,
                    unfocusedLabelColor = TextSecondary,
                    cursorColor = RecordRed,
                )

                OutlinedTextField(
                    value = webhookUrlInput,
                    onValueChange = { webhookUrlInput = it },
                    label = { Text("Webhook URL（任意）", fontSize = 12.sp) },
                    placeholder = { Text("https://agent.example/webhook", fontSize = 12.sp, color = TextSecondary) },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = webhookTokenInput,
                    onValueChange = { webhookTokenInput = it },
                    label = { Text("Authorization トークン（任意）", fontSize = 12.sp) },
                    placeholder = { Text("空欄可（接頭辞なしは Bearer 自動付与）", fontSize = 12.sp, color = TextSecondary) },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = { onSaveWebhook(webhookUrlInput, webhookTokenInput) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TextPrimary,
                            contentColor = PureBlack,
                        ),
                    ) {
                        Text("Webhook設定を保存", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 2. 権限
        Surface(
            color = SurfaceMuted,
            border = BorderStroke(1.dp, BorderSubtle),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("権限", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)

                PermissionRow("マイク権限", hasMicPermission, onRequestMic)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionRow("通知権限（録音中表示）", hasNotificationPermission, onRequestNotification)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PermissionRow("Bluetooth 接続（BTマイク切替）", hasBluetoothPermission, onRequestBluetooth)
                }
            }
        }

        // 3. 電源ボタン長押し
        Surface(
            color = SurfaceMuted,
            border = BorderStroke(1.dp, BorderSubtle),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("電源ボタン長押し", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    BoolStatusChip(ok = isDefaultAssistant, okText = "設定済み", ngText = "未設定")
                }
                Text(
                    text = "デジタルアシスタントに QuickRec を指定すると、どの画面からでも電源長押しで即録音できます。",
                    fontSize = 11.sp,
                    color = TextSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRequestAssistantRole,
                        border = BorderStroke(1.dp, BorderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text("アシスタントに指定", fontSize = 12.sp, color = TextPrimary)
                    }
                    TextButton(onClick = onOpenVoiceSettings) {
                        Text("詳細設定", fontSize = 12.sp, color = TextSecondary)
                    }
                }
            }
        }

        // 4. Nothing Phone (3a) Essential Key
        Surface(
            color = SurfaceMuted,
            border = BorderStroke(1.dp, BorderSubtle),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Essential Key / 物理キー", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    BoolStatusChip(ok = isAccessibilityEnabled, okText = "サービスON", ngText = "サービスOFF")
                }

                Text(
                    text = if (isLearningKey) {
                        "待機中… 割り当てたい物理ボタンを1回押してください"
                    } else {
                        "登録中のキー: ${settings.keyBinding?.label ?: "未登録"}"
                    },
                    fontSize = 12.sp,
                    color = if (isLearningKey) RecordRed else TextSecondary,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenAccessibilitySettings,
                        border = BorderStroke(1.dp, BorderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text("ユーザー補助設定", fontSize = 12.sp, color = TextPrimary)
                    }
                    Button(
                        onClick = onToggleKeyLearning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLearningKey) RecordRed else TextPrimary,
                            contentColor = if (isLearningKey) TextPrimary else PureBlack,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (isLearningKey) "キャンセル" else "物理キーを登録",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (settings.keyBinding != null && !isLearningKey) {
                        TextButton(onClick = onClearKeyBinding) {
                            Text("解除", fontSize = 12.sp, color = RecordRed)
                        }
                    }
                }

                HorizontalDivider(color = BorderSubtle)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAdb = !showAdb }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Nothing Phone (3a) ADB 手順", fontSize = 12.sp, color = TextSecondary)
                    Text(if (showAdb) "▲" else "▼", fontSize = 11.sp, color = TextSecondary)
                }

                if (showAdb) {
                    CommandBlock(
                        title = "純正無効化コマンド",
                        cmd = ADB_DISABLE_CMD,
                        onCopy = { onCopyText("ADB無効化コマンド", ADB_DISABLE_CMD) },
                    )
                    CommandBlock(
                        title = "元に戻す（復元）コマンド",
                        cmd = ADB_ENABLE_CMD,
                        onCopy = { onCopyText("ADB復元コマンド", ADB_ENABLE_CMD) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onRequest: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 12.sp, color = TextPrimary)
        if (granted) {
            BoolStatusChip(ok = true, okText = "許可済み", ngText = "未許可")
        } else {
            OutlinedButton(
                onClick = onRequest,
                border = BorderStroke(1.dp, RecordRed),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text("許可する", fontSize = 11.sp, color = RecordRed)
            }
        }
    }
}

@Composable
private fun BoolStatusChip(
    ok: Boolean,
    okText: String,
    ngText: String,
) {
    Surface(
        color = if (ok) ActiveGreenMuted else PureBlack,
        border = BorderStroke(1.dp, if (ok) ActiveGreen.copy(alpha = 0.4f) else BorderSubtle),
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = if (ok) okText else ngText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = if (ok) ActiveGreen else TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun UploadStatusChip(status: UploadStatus) {
    val (bg, fg) = when (status) {
        UploadStatus.IDLE -> PureBlack to TextSecondary
        UploadStatus.UPLOADING -> PureBlack to TextPrimary
        UploadStatus.SUCCESS -> ActiveGreenMuted to ActiveGreen
        UploadStatus.ERROR -> RecordRedMuted to RecordRed
    }
    Surface(
        color = bg,
        border = BorderStroke(1.dp, BorderSubtle),
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = status.label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CommandBlock(
    title: String,
    cmd: String,
    onCopy: () -> Unit,
) {
    Surface(
        color = PureBlack,
        border = BorderStroke(1.dp, BorderSubtle),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                TextButton(
                    onClick = onCopy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text("コピー", fontSize = 11.sp, color = TextSecondary)
                }
            }
            Text(
                text = cmd,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = TextSecondary,
            )
        }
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

private fun checkBluetoothPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT,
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
