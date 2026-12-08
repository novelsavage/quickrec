package com.novelsavage.quickrec.stt

import android.content.Context
import com.novelsavage.quickrec.data.SttEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class TranscriptOutcome(
    val text: String?,
    val engineLabel: String,
    val elapsedMs: Long,
    val error: String?,
)

object SpeechTranscriber {

    suspend fun transcribeFile(
        context: Context,
        audioFile: File,
        engine: SttEngine,
    ): TranscriptOutcome = withContext(Dispatchers.IO) {
        if (engine == SttEngine.OFF) {
            return@withContext TranscriptOutcome(null, "オフ", 0L, null)
        }
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext TranscriptOutcome(null, engine.label, 0L, "音声ファイルが見つかりません")
        }
        if (engine == SttEngine.REAZON_JA && !ReazonSpeechTranscriber.isModelReady(context)) {
            val dir = ReazonSpeechTranscriber.modelDir(context).absolutePath
            return@withContext TranscriptOutcome(
                text = null,
                engineLabel = "ReazonSpeech (日本語)",
                elapsedMs = 0L,
                error = "日本語モデル未配置: $dir",
            )
        }
        if (engine == SttEngine.SENSE_VOICE && !SenseVoiceTranscriber.isModelReady(context)) {
            val dir = SenseVoiceTranscriber.modelDir(context).absolutePath
            return@withContext TranscriptOutcome(
                text = null,
                engineLabel = "SenseVoice-Small",
                elapsedMs = 0L,
                error = "モデル未配置: $dir",
            )
        }

        var decoded: DecodedPcm? = null
        return@withContext try {
            decoded = AudioDecoder.decodeTo16kMono(context, audioFile)
            if (decoded.samples.isEmpty()) {
                TranscriptOutcome(null, engine.label, 0L, "音声データをデコードできませんでした")
            } else {
                when (engine) {
                    SttEngine.REAZON_JA -> ReazonSpeechTranscriber.transcribe(
                        context = context,
                        samples = decoded.samples,
                        sampleRate = decoded.sampleRate,
                    )

                    SttEngine.SENSE_VOICE -> SenseVoiceTranscriber.transcribe(
                        context = context,
                        samples = decoded.samples,
                        sampleRate = decoded.sampleRate,
                    )

                    SttEngine.ANDROID_OS -> AndroidSpeechTranscriber.transcribe(
                        context = context,
                        pcmFile = decoded.pcmFile,
                        sampleRate = decoded.sampleRate,
                    )

                    SttEngine.OFF -> TranscriptOutcome(null, "オフ", 0L, null)
                }
            }
        } catch (t: Throwable) {
            TranscriptOutcome(
                text = null,
                engineLabel = engine.label,
                elapsedMs = 0L,
                error = t.message ?: "音声デコードエラー",
            )
        } finally {
            runCatching { decoded?.pcmFile?.delete() }
        }
    }
}
