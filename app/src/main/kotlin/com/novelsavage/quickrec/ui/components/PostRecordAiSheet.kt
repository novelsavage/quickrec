package com.novelsavage.quickrec.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelsavage.quickrec.data.RecordingFormatters
import com.novelsavage.quickrec.data.RecordingItem
import com.novelsavage.quickrec.data.SharePayloadMode
import com.novelsavage.quickrec.data.SttEngine
import com.novelsavage.quickrec.share.AiTargetApp
import com.novelsavage.quickrec.ui.theme.ActiveGreen
import com.novelsavage.quickrec.ui.theme.BorderSubtle
import com.novelsavage.quickrec.ui.theme.PureBlack
import com.novelsavage.quickrec.ui.theme.RecordRed
import com.novelsavage.quickrec.ui.theme.SurfaceMuted
import com.novelsavage.quickrec.ui.theme.TextPrimary
import com.novelsavage.quickrec.ui.theme.TextSecondary

@Composable
fun PostRecordAiSheet(
    item: RecordingItem,
    isPlaying: Boolean,
    isRetryingStt: Boolean,
    retryError: String?,
    hasWebhookUrl: Boolean,
    installedTargets: List<AiTargetApp>,
    onPlayToggle: () -> Unit,
    onCopyText: (String) -> Unit,
    onRetryEngine: (SttEngine) -> Unit,
    onSendToApp: (AiTargetApp, SharePayloadMode) -> Unit,
    onSendWebhook: () -> Unit,
    onSendOsShare: (SharePayloadMode) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasTranscript = !item.transcript.isNullOrBlank()
    var payloadMode by remember(item.id, hasTranscript) {
        mutableStateOf(if (hasTranscript) SharePayloadMode.TEXT else SharePayloadMode.AUDIO)
    }

    val isExternalMic = item.micName != "本体マイク"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // メタ + 試聴 + 閉じる
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${RecordingFormatters.formatDuration(item.durationMillis)} · ${RecordingFormatters.formatDateTime(item.createdAtMillis)}",
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isExternalMic) ActiveGreen else Color(0x80FFFFFF)),
                    )
                    Text(
                        text = item.micName,
                        fontSize = 11.sp,
                        color = TextSecondary,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPlayToggle,
                    border = BorderStroke(1.dp, BorderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (isPlaying) "■ 停止" else "▶ 試聴",
                        fontSize = 11.sp,
                        color = TextPrimary,
                    )
                }
                TextButton(
                    onClick = onClose,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text("閉じる", fontSize = 12.sp, color = TextSecondary)
                }
            }
        }

        // 文字起こしプレビュー＋エンジン比較再実行
        Surface(
            color = SurfaceMuted,
            border = BorderStroke(1.dp, BorderSubtle),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val engineBadge = buildString {
                        append(item.transcriptEngine ?: "音声認識")
                        if (item.transcriptElapsedMs != null) {
                            append(" · ${item.transcriptElapsedMs}ms")
                        }
                    }
                    Text(
                        text = if (isRetryingStt) "文字起こし中…" else engineBadge,
                        fontSize = 10.sp,
                        color = TextSecondary,
                    )
                    if (hasTranscript && !isRetryingStt) {
                        Text(
                            text = "コピー",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onCopyText(item.transcript.orEmpty()) }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                when {
                    isRetryingStt -> {
                        Text(
                            text = "変換しています…",
                            fontSize = 12.sp,
                            color = TextSecondary,
                        )
                    }

                    hasTranscript -> {
                        Text(
                            text = item.transcript.orEmpty(),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = TextPrimary,
                        )
                    }

                    else -> {
                        Text(
                            text = retryError ?: "音声ファイルのみ保存されています（下のボタンで文字起こしテスト可能）",
                            fontSize = 12.sp,
                            color = if (retryError != null) RecordRed else TextSecondary,
                        )
                    }
                }

                // 比較再変換ショートカット
                if (!isRetryingStt) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (item.transcriptEngine != "ReazonSpeech (日本語)") {
                            Text(
                                text = "日本語特化で変換",
                                fontSize = 11.sp,
                                color = Color(0xCCFFFFFF),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onRetryEngine(SttEngine.REAZON_JA) }
                                    .padding(vertical = 2.dp),
                            )
                        }
                        if (item.transcriptEngine != "SenseVoice-Small") {
                            Text(
                                text = "SenseVoiceで変換",
                                fontSize = 11.sp,
                                color = Color(0xCCFFFFFF),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onRetryEngine(SttEngine.SENSE_VOICE) }
                                    .padding(vertical = 2.dp),
                            )
                        }
                        if (item.transcriptEngine != "OS標準") {
                            Text(
                                text = "OS標準で変換",
                                fontSize = 11.sp,
                                color = Color(0xCCFFFFFF),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onRetryEngine(SttEngine.ANDROID_OS) }
                                    .padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        // 送信形式 3 択
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SharePayloadMode.entries.forEach { mode ->
                val enabled = mode == SharePayloadMode.AUDIO || hasTranscript
                val selected = payloadMode == mode
                Text(
                    text = mode.label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        !enabled -> Color(0x33FFFFFF)
                        selected -> TextPrimary
                        else -> Color(0x73FFFFFF)
                    },
                    textDecoration = if (selected) TextDecoration.Underline else TextDecoration.None,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = enabled) { payloadMode = mode }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        // 1 タップ AI 直行グリッド（OS 共有シートをスキップ）
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "1タップで直接渡す",
                fontSize = 10.sp,
                color = TextSecondary,
            )

            val buttons = buildList<AiGridAction> {
                installedTargets.take(6).forEach { app ->
                    add(AiGridAction.App(app))
                }
                add(AiGridAction.Webhook(hasWebhookUrl))
                add(AiGridAction.OsShare)
            }

            buttons.chunked(4).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowItems.forEach { entry ->
                        when (entry) {
                            is AiGridAction.App -> {
                                AiGridTile(
                                    label = entry.app.label,
                                    dimmed = false,
                                    onClick = { onSendToApp(entry.app, payloadMode) },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            is AiGridAction.Webhook -> {
                                AiGridTile(
                                    label = "Webhook",
                                    dimmed = !entry.configured,
                                    onClick = onSendWebhook,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            AiGridAction.OsShare -> {
                                AiGridTile(
                                    label = "その他…",
                                    dimmed = true,
                                    onClick = { onSendOsShare(payloadMode) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    repeat(4 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private sealed class AiGridAction {
    data class App(val app: AiTargetApp) : AiGridAction()
    data class Webhook(val configured: Boolean) : AiGridAction()
    data object OsShare : AiGridAction()
}

@Composable
private fun AiGridTile(
    label: String,
    dimmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (dimmed) PureBlack else SurfaceMuted,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = modifier.height(42.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (dimmed) TextSecondary else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
