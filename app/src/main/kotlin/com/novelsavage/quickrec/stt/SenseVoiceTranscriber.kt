package com.novelsavage.quickrec.stt

import android.content.Context
import android.os.SystemClock
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object SenseVoiceTranscriber {

    private val lock = Any()

    @Volatile
    private var cachedRecognizer: OfflineRecognizer? = null
    private var cachedModelPath: String? = null

    fun modelDir(context: Context): File {
        val internal = File(context.filesDir, "models/sense-voice")
        if (hasModelFiles(internal)) return internal
        val external = context.getExternalFilesDir("models")?.let { File(it, "sense-voice") }
        if (external != null && hasModelFiles(external)) return external
        return internal
    }

    fun isModelReady(context: Context): Boolean {
        return hasModelFiles(modelDir(context))
    }

    private fun hasModelFiles(dir: File): Boolean {
        val model = File(dir, "model.int8.onnx")
        val tokens = File(dir, "tokens.txt")
        return model.exists() && model.length() > 0L && tokens.exists() && tokens.length() > 0L
    }

    suspend fun transcribe(
        context: Context,
        samples: FloatArray,
        sampleRate: Int,
    ): TranscriptOutcome = withContext(Dispatchers.IO) {
        val dir = modelDir(context)
        val modelFile = File(dir, "model.int8.onnx")
        val tokensFile = File(dir, "tokens.txt")
        if (!modelFile.exists() || !tokensFile.exists()) {
            return@withContext TranscriptOutcome(
                text = null,
                engineLabel = "SenseVoice-Small",
                elapsedMs = 0L,
                error = "SenseVoice モデル未配置 (${dir.absolutePath})",
            )
        }

        val startMs = SystemClock.elapsedRealtime()
        return@withContext runCatching {
            val recognizer = getOrCreateRecognizer(modelFile, tokensFile)
            val rawText = synchronized(lock) {
                val stream = recognizer.createStream()
                try {
                    stream.acceptWaveform(samples, sampleRate)
                    recognizer.decode(stream)
                    recognizer.getResult(stream).text
                } finally {
                    stream.release()
                }
            }
            val cleaned = cleanSenseVoiceText(rawText)
            val elapsed = SystemClock.elapsedRealtime() - startMs
            if (cleaned.isEmpty()) {
                TranscriptOutcome(
                    text = null,
                    engineLabel = "SenseVoice-Small",
                    elapsedMs = elapsed,
                    error = "音声を検出できませんでした",
                )
            } else {
                TranscriptOutcome(
                    text = cleaned,
                    engineLabel = "SenseVoice-Small",
                    elapsedMs = elapsed,
                    error = null,
                )
            }
        }.getOrElse { e ->
            TranscriptOutcome(
                text = null,
                engineLabel = "SenseVoice-Small",
                elapsedMs = SystemClock.elapsedRealtime() - startMs,
                error = e.message ?: "SenseVoice 推論エラー",
            )
        }
    }

    private fun getOrCreateRecognizer(modelFile: File, tokensFile: File): OfflineRecognizer {
        synchronized(lock) {
            val path = modelFile.absolutePath
            val current = cachedRecognizer
            if (current != null && cachedModelPath == path) {
                return current
            }
            current?.release()
            val config = OfflineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = 16_000, featureDim = 80),
                modelConfig = OfflineModelConfig(
                    senseVoice = OfflineSenseVoiceModelConfig(
                        model = path,
                        language = "ja",
                        useInverseTextNormalization = true,
                    ),
                    tokens = tokensFile.absolutePath,
                    numThreads = 4,
                    provider = "cpu",
                    debug = false,
                ),
            )
            val created = OfflineRecognizer(assetManager = null, config = config)
            cachedRecognizer = created
            cachedModelPath = path
            return created
        }
    }

    private fun cleanSenseVoiceText(raw: String): String {
        return raw.replace(Regex("<\\|[^|]+\\|>"), "").trim()
    }
}
