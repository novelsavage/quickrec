package com.novelsavage.quickrec.recording

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.novelsavage.quickrec.R
import com.novelsavage.quickrec.assist.AssistRecordActivity
import com.novelsavage.quickrec.data.PostRecordAction
import com.novelsavage.quickrec.data.QuickRecPrefs
import com.novelsavage.quickrec.data.RecordingFormatters
import com.novelsavage.quickrec.data.RecordingRepository
import com.novelsavage.quickrec.data.UploadStatus
import com.novelsavage.quickrec.data.WebhookResult
import com.novelsavage.quickrec.data.WebhookUploader
import com.novelsavage.quickrec.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.sqrt

class QuickRecForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaRecorder: MediaRecorder? = null
    private var currentOutputFile: File? = null
    private var recordingStartWallMillis: Long = 0L
    private var recordingStartElapsedMillis: Long = 0L
    private var meterJob: Job? = null

    @Volatile
    private var isStopping: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart()
            ACTION_STOP -> handleStop(cancel = false)
            ACTION_CANCEL -> handleStop(cancel = true)
            else -> {
                if (!RecordingState.isRecording.value) {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        meterJob?.cancel()
        releaseRecorderSafely()
        if (RecordingState.isRecording.value) {
            RecordingState.setRecording(false)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleStart() {
        // startForegroundService 契約違反を防ぐため最初にフォアグラウンド通知を昇格する
        promoteToForeground(
            title = "QuickRec 録音中",
            text = "タップして録音画面を開く・停止する",
            includeActions = true,
        )

        if (RecordingState.isRecording.value) {
            return
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMic) {
            RecordingState.postBanner("マイク権限が必要です。アプリ画面から許可してください。")
            finishServiceImmediately()
            return
        }

        val nowWall = System.currentTimeMillis()
        val outputFile = RecordingRepository.createOutputFile(this, nowWall)

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        val started = runCatching {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioSamplingRate(44_100)
            recorder.setAudioEncodingBitRate(128_000)
            recorder.setAudioChannels(1)
            recorder.setOutputFile(outputFile.absolutePath)
            recorder.prepare()
            recorder.start()
        }

        if (started.isFailure) {
            runCatching { recorder.release() }
            runCatching { outputFile.delete() }
            RecordingState.postBanner("マイクの起動に失敗しました: ${started.exceptionOrNull()?.message ?: "不明なエラー"}")
            finishServiceImmediately()
            return
        }

        mediaRecorder = recorder
        currentOutputFile = outputFile
        recordingStartWallMillis = nowWall
        recordingStartElapsedMillis = SystemClock.elapsedRealtime()
        isStopping = false

        RecordingState.clearShareRequest()
        RecordingState.setRecording(true)
        vibrateStart()

        meterJob?.cancel()
        meterJob = serviceScope.launch {
            while (isActive && RecordingState.isRecording.value) {
                val elapsed = SystemClock.elapsedRealtime() - recordingStartElapsedMillis
                val rawAmp = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalized = sqrt((rawAmp.coerceIn(0, 32_767) / 32_767.0)).toFloat()
                RecordingState.updateMeter(elapsed, normalized)
                delay(65L)
            }
        }
    }

    private fun handleStop(cancel: Boolean) {
        if (!RecordingState.isRecording.value || isStopping) {
            if (!RecordingState.isRecording.value) {
                finishServiceImmediately()
            }
            return
        }

        isStopping = true
        meterJob?.cancel()
        meterJob = null

        val durationMillis = (SystemClock.elapsedRealtime() - recordingStartElapsedMillis).coerceAtLeast(0L)
        val file = currentOutputFile
        val startWall = recordingStartWallMillis

        val stoppedCleanly = runCatching {
            mediaRecorder?.stop()
        }.isSuccess
        releaseRecorderSafely()
        currentOutputFile = null
        RecordingState.setRecording(false)

        if (cancel) {
            vibrateCancel()
            runCatching { file?.delete() }
            RecordingState.postBanner("録音をキャンセルしました")
            finishServiceImmediately()
            return
        }

        if (!stoppedCleanly || file == null || !file.exists() || file.length() <= 0L) {
            vibrateCancel()
            runCatching { file?.delete() }
            RecordingState.postBanner("録音が短すぎたため保存できませんでした")
            finishServiceImmediately()
            return
        }

        vibrateStop()

        val item = RecordingRepository.registerCompletedRecording(
            context = this,
            file = file,
            createdAtMillis = startWall,
            durationMillis = durationMillis,
        )

        val settings = QuickRecPrefs.getSettings(this)
        when (settings.postAction) {
            PostRecordAction.SHARE -> {
                RecordingState.requestShare(item.filePath)
                RecordingState.postBanner("録音完了（${RecordingFormatters.formatDuration(durationMillis)}）— 共有シートへ渡せます")
                finishServiceImmediately()
            }

            PostRecordAction.SAVE_ONLY -> {
                RecordingState.postBanner("端末に保存しました（${RecordingFormatters.formatDuration(durationMillis)}）")
                finishServiceImmediately()
            }

            PostRecordAction.WEBHOOK -> {
                if (settings.webhookUrl.isBlank()) {
                    RecordingRepository.updateUploadStatus(
                        context = this,
                        id = item.id,
                        status = UploadStatus.ERROR,
                        message = "Webhook URLが未設定です",
                    )
                    RecordingState.postBanner("保存しました（Webhook URL未設定のため送信スキップ）")
                    finishServiceImmediately()
                    return
                }

                promoteToForeground(
                    title = "QuickRec 送信中",
                    text = "Webhookへ音声を送信しています…",
                    includeActions = false,
                )
                RecordingRepository.updateUploadStatus(this, item.id, UploadStatus.UPLOADING, "送信中…")

                serviceScope.launch {
                    when (
                        val result = WebhookUploader.upload(
                            urlString = settings.webhookUrl,
                            authToken = settings.webhookAuthToken,
                            fieldName = settings.webhookFieldName,
                            item = item,
                        )
                    ) {
                        is WebhookResult.Success -> {
                            RecordingRepository.updateUploadStatus(
                                context = this@QuickRecForegroundService,
                                id = item.id,
                                status = UploadStatus.SUCCESS,
                                message = result.message,
                            )
                            RecordingState.postBanner("Webhookへ送信しました（${result.message}）")
                        }

                        is WebhookResult.Failure -> {
                            RecordingRepository.updateUploadStatus(
                                context = this@QuickRecForegroundService,
                                id = item.id,
                                status = UploadStatus.ERROR,
                                message = result.message,
                            )
                            RecordingState.postBanner("Webhook送信失敗: ${result.message}")
                        }
                    }
                    finishServiceImmediately()
                }
            }
        }
    }

    private fun releaseRecorderSafely() {
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
    }

    private fun finishServiceImmediately() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun promoteToForeground(
        title: String,
        text: String,
        includeActions: Boolean,
    ) {
        val notification = buildNotification(title, text, includeActions)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun buildNotification(
        title: String,
        text: String,
        includeActions: Boolean,
    ): Notification {
        val openTarget = if (includeActions) {
            Intent(this, AssistRecordActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(AssistRecordActivity.EXTRA_AUTO_START, false)
            }
        } else {
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        }

        val contentPendingIntent = PendingIntent.getActivity(
            this,
            101,
            openTarget,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic_tile)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (includeActions) {
            val stopIntent = Intent(this, QuickRecForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            val stopPi = PendingIntent.getService(
                this,
                102,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val cancelIntent = Intent(this, QuickRecForegroundService::class.java).apply {
                action = ACTION_CANCEL
            }
            val cancelPi = PendingIntent.getService(
                this,
                103,
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "完了して渡す", stopPi)
            builder.addAction(0, "キャンセル", cancelPi)
        }

        return builder.build()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "QuickRec 録音ステータス",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "物理ボタン録音中の通知を表示します"
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun vibrateStart() {
        vibrateEffect(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun vibrateStop() {
        vibrateEffect(VibrationEffect.createWaveform(longArrayOf(0L, 35L, 55L, 45L), -1))
    }

    private fun vibrateCancel() {
        vibrateEffect(VibrationEffect.createOneShot(20L, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun vibrateEffect(effect: VibrationEffect) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Vibrator::class.java)
                v?.vibrate(effect)
            }
        }
    }

    companion object {
        const val ACTION_START = "com.novelsavage.quickrec.action.START"
        const val ACTION_STOP = "com.novelsavage.quickrec.action.STOP"
        const val ACTION_CANCEL = "com.novelsavage.quickrec.action.CANCEL"

        private const val CHANNEL_ID = "quickrec_recording"
        private const val NOTIFICATION_ID = 4101

        fun start(context: Context) {
            val intent = Intent(context, QuickRecForegroundService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, QuickRecForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, QuickRecForegroundService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }
    }
}
