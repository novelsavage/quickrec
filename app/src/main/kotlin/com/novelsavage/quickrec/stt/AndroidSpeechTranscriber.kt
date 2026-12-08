package com.novelsavage.quickrec.stt

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

object AndroidSpeechTranscriber {

    private const val RECOGNITION_TIMEOUT_MS = 18_000L

    fun isAvailable(context: Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    }

    suspend fun transcribe(
        context: Context,
        pcmFile: File,
        sampleRate: Int,
    ): TranscriptOutcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return TranscriptOutcome(
                text = null,
                engineLabel = "OS標準",
                elapsedMs = 0L,
                error = "Android 13 未満ではファイル音声のOS認識非対応です",
            )
        }
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            return TranscriptOutcome(
                text = null,
                engineLabel = "OS標準",
                elapsedMs = 0L,
                error = "端末のオンデバイス音声認識が利用できません",
            )
        }

        val startMs = SystemClock.elapsedRealtime()
        val result = withTimeoutOrNull(RECOGNITION_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                runOnDeviceRecognizer(context, pcmFile, sampleRate, startMs)
            }
        }

        return result ?: TranscriptOutcome(
            text = null,
            engineLabel = "OS標準",
            elapsedMs = SystemClock.elapsedRealtime() - startMs,
            error = "OS標準認識がタイムアウトしました",
        )
    }

    private suspend fun runOnDeviceRecognizer(
        context: Context,
        pcmFile: File,
        sampleRate: Int,
        startMs: Long,
    ): TranscriptOutcome = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            cont.resume(TranscriptOutcome(null, "OS標準", 0L, "非対応OS"))
            return@suspendCancellableCoroutine
        }

        var recognizer: SpeechRecognizer? = null
        var pfd: ParcelFileDescriptor? = null

        fun cleanup() {
            runCatching { pfd?.close() }
            pfd = null
            runCatching { recognizer?.destroy() }
            recognizer = null
        }

        cont.invokeOnCancellation {
            cleanup()
        }

        try {
            val localPfd = ParcelFileDescriptor.open(pcmFile, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd = localPfd
            val localRecognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            recognizer = localRecognizer

            localRecognizer.setRecognitionListener(
                object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}

                    override fun onError(error: Int) {
                        val elapsed = SystemClock.elapsedRealtime() - startMs
                        cleanup()
                        if (cont.isActive) {
                            cont.resume(
                                TranscriptOutcome(
                                    text = null,
                                    engineLabel = "OS標準",
                                    elapsedMs = elapsed,
                                    error = mapSpeechError(error),
                                ),
                            )
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val elapsed = SystemClock.elapsedRealtime() - startMs
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        cleanup()
                        if (cont.isActive) {
                            if (text.isEmpty()) {
                                cont.resume(
                                    TranscriptOutcome(
                                        text = null,
                                        engineLabel = "OS標準",
                                        elapsedMs = elapsed,
                                        error = "音声が認識できませんでした (OS標準)",
                                    ),
                                )
                            } else {
                                cont.resume(
                                    TranscriptOutcome(
                                        text = text,
                                        engineLabel = "OS標準",
                                        elapsedMs = elapsed,
                                        error = null,
                                    ),
                                )
                            }
                        }
                    }
                },
            )

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP")
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, localPfd)
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, sampleRate)
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            }
            localRecognizer.startListening(intent)
        } catch (t: Throwable) {
            val elapsed = SystemClock.elapsedRealtime() - startMs
            cleanup()
            if (cont.isActive) {
                cont.resume(
                    TranscriptOutcome(
                        text = null,
                        engineLabel = "OS標準",
                        elapsedMs = elapsed,
                        error = t.message ?: "OS標準認識の開始に失敗しました",
                    ),
                )
            }
        }
    }

    private fun mapSpeechError(code: Int): String {
        return when (code) {
            SpeechRecognizer.ERROR_AUDIO -> "音声入力エラー ($code)"
            SpeechRecognizer.ERROR_CLIENT -> "クライアントエラー ($code)"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "権限不足 ($code)"
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "日本語パック未対応 ($code)"
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "日本語パック未取得 ($code)"
            SpeechRecognizer.ERROR_NO_MATCH -> "音声を認識できませんでした"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "認識サービスがビジーです"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "無音または認識タイムアウト"
            else -> "OS標準認識エラー ($code)"
        }
    }
}
