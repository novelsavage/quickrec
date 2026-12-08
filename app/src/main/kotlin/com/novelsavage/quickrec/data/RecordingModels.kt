package com.novelsavage.quickrec.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PostRecordAction(
    val id: String,
    val label: String,
    val overlayHint: String,
) {
    SHARE(
        id = "share",
        label = "AI直行シートを開く",
        overlayHint = "完了後にAI直行シートを開きます",
    ),
    WEBHOOK(
        id = "webhook",
        label = "Webhookへ自動送信",
        overlayHint = "完了後にWebhookへ自動送信します",
    ),
    SAVE_ONLY(
        id = "save_only",
        label = "端末に保存のみ",
        overlayHint = "完了後に端末へ保存します",
    );

    companion object {
        fun fromId(id: String?): PostRecordAction {
            return entries.firstOrNull { it.id == id } ?: SHARE
        }
    }
}

enum class MicPreference(
    val id: String,
    val label: String,
) {
    AUTO("auto", "自動"),
    BUILTIN("builtin", "本体マイク"),
    BLUETOOTH("bluetooth", "Bluetooth"),
    EXTERNAL("external", "外部マイク");

    companion object {
        fun fromId(id: String?): MicPreference {
            return entries.firstOrNull { it.id == id } ?: AUTO
        }
    }
}

enum class SttEngine(
    val id: String,
    val label: String,
) {
    REAZON_JA("reazon_ja", "ReazonSpeech (日本語)"),
    SENSE_VOICE("sense_voice", "SenseVoice-Small"),
    ANDROID_OS("android_os", "OS標準 (Android)"),
    OFF("off", "オフ");

    companion object {
        fun fromId(id: String?): SttEngine {
            return entries.firstOrNull { it.id == id } ?: REAZON_JA
        }
    }
}

enum class SharePayloadMode(
    val id: String,
    val label: String,
) {
    TEXT("text", "テキスト"),
    AUDIO("audio", "音声(.m4a)"),
    BOTH("both", "両方");
}

data class AudioInputOption(
    val deviceId: Int,
    val name: String,
    val preference: MicPreference,
    val deviceType: Int,
    val isExternal: Boolean,
)

enum class UploadStatus(val id: String, val label: String) {
    IDLE("idle", "未送信"),
    UPLOADING("uploading", "送信中…"),
    SUCCESS("success", "送信済み"),
    ERROR("error", "送信エラー");

    companion object {
        fun fromId(id: String?): UploadStatus {
            return entries.firstOrNull { it.id == id } ?: IDLE
        }
    }
}

data class KeyBinding(
    val keyCode: Int,
    val scanCode: Int,
    val label: String,
) {
    fun matches(eventKeyCode: Int, eventScanCode: Int): Boolean {
        if (keyCode == 0 && scanCode == 0) return false
        if (keyCode != 0) {
            return eventKeyCode == keyCode
        }
        return eventKeyCode == 0 && scanCode != 0 && eventScanCode == scanCode
    }
}

data class QuickRecSettings(
    val postAction: PostRecordAction = PostRecordAction.SHARE,
    val micPreference: MicPreference = MicPreference.AUTO,
    val sttEngine: SttEngine = SttEngine.REAZON_JA,
    val autoCopyTranscript: Boolean = true,
    val webhookUrl: String = "",
    val webhookAuthToken: String = "",
    val webhookFieldName: String = "file",
    val keyBinding: KeyBinding? = null,
)

data class RecordingItem(
    val id: String,
    val fileName: String,
    val filePath: String,
    val createdAtMillis: Long,
    val durationMillis: Long,
    val micName: String = "本体マイク",
    val mediaStoreUri: String? = null,
    val uploadStatus: UploadStatus = UploadStatus.IDLE,
    val uploadMessage: String? = null,
    val transcript: String? = null,
    val transcriptEngine: String? = null,
    val transcriptElapsedMs: Long? = null,
    val lastSharedTarget: String? = null,
)

object RecordingFormatters {
    fun formatDuration(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatMinutesSeconds(millis: Long): String {
        return formatDuration(millis)
    }

    fun buildRecordingFileName(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        return "QuickRec_${sdf.format(Date(epochMillis))}.m4a"
    }

    fun formatDateTime(epochMillis: Long): String {
        val sdf = SimpleDateFormat("MM/dd HH:mm:ss", Locale.JAPAN)
        return sdf.format(Date(epochMillis))
    }

    fun buildAuthorizationHeader(rawToken: String): String? {
        val trimmed = rawToken.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.US)
        return if (
            lower.startsWith("bearer ") ||
            lower.startsWith("basic ") ||
            lower.startsWith("token ")
        ) {
            trimmed
        } else {
            "Bearer $trimmed"
        }
    }
}
