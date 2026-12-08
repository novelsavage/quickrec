package com.novelsavage.quickrec.stt

import android.content.Context
import android.os.SystemClock
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ReazonSpeechTranscriber {

    private data class ModelFiles(
        val encoder: File,
        val decoder: File,
        val joiner: File,
        val tokens: File,
    )

    private val lock = Any()

    @Volatile
    private var cachedRecognizer: OfflineRecognizer? = null
    private var cachedKey: String? = null

    fun modelDir(context: Context): File {
        val internal = File(context.filesDir, "models/reazonspeech")
        if (resolveFiles(internal) != null) return internal
        val external = context.getExternalFilesDir("models")?.let { File(it, "reazonspeech") }
        if (external != null && resolveFiles(external) != null) return external
        return internal
    }

    fun isModelReady(context: Context): Boolean {
        return resolveFiles(modelDir(context)) != null
    }

    private fun resolveFiles(dir: File): ModelFiles? {
        if (!dir.exists() || !dir.isDirectory) return null
        val encoder = firstValid(
            dir,
            "encoder-epoch-99-avg-1.int8.onnx",
            "encoder.int8.onnx",
            "encoder-epoch-99-avg-1.onnx",
            "encoder.onnx",
        ) ?: return null
        val decoder = firstValid(
            dir,
            "decoder-epoch-99-avg-1.onnx",
            "decoder.onnx",
            "decoder-epoch-99-avg-1.int8.onnx",
            "decoder.int8.onnx",
        ) ?: return null
        val joiner = firstValid(
            dir,
            "joiner-epoch-99-avg-1.int8.onnx",
            "joiner.int8.onnx",
            "joiner-epoch-99-avg-1.onnx",
            "joiner.onnx",
        ) ?: return null
        val tokens = firstValid(dir, "tokens.txt") ?: return null
        return ModelFiles(
            encoder = encoder,
            decoder = decoder,
            joiner = joiner,
            tokens = tokens,
        )
    }

    private fun firstValid(dir: File, vararg names: String): File? {
        for (name in names) {
            val f = File(dir, name)
            if (f.exists() && f.length() > 0L) return f
        }
        return null
    }

    suspend fun transcribe(
        context: Context,
        samples: FloatArray,
        sampleRate: Int,
    ): TranscriptOutcome = withContext(Dispatchers.IO) {
        val dir = modelDir(context)
        val files = resolveFiles(dir)
            ?: return@withContext TranscriptOutcome(
                text = null,
                engineLabel = "ReazonSpeech (日本語)",
                elapsedMs = 0L,
                error = "ReazonSpeech モデル未配置 (${dir.absolutePath})",
            )

        val startMs = SystemClock.elapsedRealtime()
        return@withContext runCatching {
            val recognizer = getOrCreateRecognizer(files)
            val text = synchronized(lock) {
                val stream = recognizer.createStream()
                try {
                    stream.acceptWaveform(samples, sampleRate)
                    recognizer.decode(stream)
                    recognizer.getResult(stream).text.trim()
                } finally {
                    stream.release()
                }
            }
            val elapsed = SystemClock.elapsedRealtime() - startMs
            if (text.isEmpty()) {
                TranscriptOutcome(
                    text = null,
                    engineLabel = "ReazonSpeech (日本語)",
                    elapsedMs = elapsed,
                    error = "音声を検出できませんでした",
                )
            } else {
                TranscriptOutcome(
                    text = text,
                    engineLabel = "ReazonSpeech (日本語)",
                    elapsedMs = elapsed,
                    error = null,
                )
            }
        }.getOrElse { e ->
            TranscriptOutcome(
                text = null,
                engineLabel = "ReazonSpeech (日本語)",
                elapsedMs = SystemClock.elapsedRealtime() - startMs,
                error = e.message ?: "ReazonSpeech 推論エラー",
            )
        }
    }

    private fun getOrCreateRecognizer(files: ModelFiles): OfflineRecognizer {
        synchronized(lock) {
            val key = "${files.encoder.absolutePath}|${files.decoder.absolutePath}|${files.joiner.absolutePath}|${files.tokens.absolutePath}"
            val current = cachedRecognizer
            if (current != null && cachedKey == key) {
                return current
            }
            current?.release()
            val config = OfflineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = 16_000, featureDim = 80),
                modelConfig = OfflineModelConfig(
                    transducer = OfflineTransducerModelConfig(
                        encoder = files.encoder.absolutePath,
                        decoder = files.decoder.absolutePath,
                        joiner = files.joiner.absolutePath,
                    ),
                    tokens = files.tokens.absolutePath,
                    modelType = "transducer",
                    numThreads = 4,
                    provider = "cpu",
                    debug = false,
                ),
                decodingMethod = "greedy_search",
            )
            val created = OfflineRecognizer(assetManager = null, config = config)
            cachedRecognizer = created
            cachedKey = key
            return created
        }
    }
}
