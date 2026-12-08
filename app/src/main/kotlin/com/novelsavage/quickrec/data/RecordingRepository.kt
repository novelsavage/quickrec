package com.novelsavage.quickrec.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object RecordingRepository {
    private const val RECORDINGS_DIR = "recordings"
    private const val META_FILE = "recordings_meta.json"

    private val lock = Any()
    private val _recordings = MutableStateFlow<List<RecordingItem>>(emptyList())
    val recordings: StateFlow<List<RecordingItem>> = _recordings.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureLoaded(context: Context) {
        if (!initialized) {
            synchronized(lock) {
                if (!initialized) {
                    val items = loadMetaLocked(context.applicationContext)
                        .filter { File(it.filePath).exists() && File(it.filePath).length() > 0L }
                    saveMetaLocked(context.applicationContext, items)
                    _recordings.value = items
                    initialized = true
                }
            }
        }
    }

    fun createOutputFile(context: Context, epochMillis: Long): File {
        val dir = File(context.applicationContext.filesDir, RECORDINGS_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val baseName = RecordingFormatters.buildRecordingFileName(epochMillis)
        var candidate = File(dir, baseName)
        var index = 1
        while (candidate.exists()) {
            val stem = baseName.removeSuffix(".m4a")
            candidate = File(dir, "${stem}_$index.m4a")
            index++
        }
        return candidate
    }

    fun registerCompletedRecording(
        context: Context,
        file: File,
        createdAtMillis: Long,
        durationMillis: Long,
        micName: String = "本体マイク",
    ): RecordingItem {
        val appContext = context.applicationContext
        ensureLoaded(appContext)
        val mediaUri = exportToMediaStore(appContext, file, createdAtMillis)
        val item = RecordingItem(
            id = UUID.randomUUID().toString(),
            fileName = file.name,
            filePath = file.absolutePath,
            createdAtMillis = createdAtMillis,
            durationMillis = durationMillis,
            micName = micName.ifBlank { "本体マイク" },
            mediaStoreUri = mediaUri,
            uploadStatus = UploadStatus.IDLE,
            uploadMessage = null,
        )
        synchronized(lock) {
            val updated = listOf(item) + _recordings.value
            saveMetaLocked(appContext, updated)
            _recordings.value = updated
        }
        return item
    }

    fun updateUploadStatus(
        context: Context,
        id: String,
        status: UploadStatus,
        message: String? = null,
    ) {
        val appContext = context.applicationContext
        ensureLoaded(appContext)
        synchronized(lock) {
            val updated = _recordings.value.map { item ->
                if (item.id == id) {
                    item.copy(uploadStatus = status, uploadMessage = message)
                } else {
                    item
                }
            }
            saveMetaLocked(appContext, updated)
            _recordings.value = updated
        }
    }

    fun updateTranscript(
        context: Context,
        id: String,
        text: String?,
        engineLabel: String?,
        elapsedMs: Long?,
    ) {
        val appContext = context.applicationContext
        ensureLoaded(appContext)
        synchronized(lock) {
            val updated = _recordings.value.map { item ->
                if (item.id == id) {
                    item.copy(
                        transcript = text,
                        transcriptEngine = engineLabel,
                        transcriptElapsedMs = elapsedMs,
                    )
                } else {
                    item
                }
            }
            saveMetaLocked(appContext, updated)
            _recordings.value = updated
        }
    }

    fun updateSharedTarget(
        context: Context,
        id: String,
        targetLabel: String,
    ) {
        val appContext = context.applicationContext
        ensureLoaded(appContext)
        synchronized(lock) {
            val updated = _recordings.value.map { item ->
                if (item.id == id) {
                    item.copy(lastSharedTarget = targetLabel)
                } else {
                    item
                }
            }
            saveMetaLocked(appContext, updated)
            _recordings.value = updated
        }
    }

    fun deleteRecording(context: Context, id: String) {
        val appContext = context.applicationContext
        ensureLoaded(appContext)
        var target: RecordingItem? = null
        synchronized(lock) {
            target = _recordings.value.firstOrNull { it.id == id }
            val updated = _recordings.value.filterNot { it.id == id }
            saveMetaLocked(appContext, updated)
            _recordings.value = updated
        }
        target?.let { item ->
            runCatching { File(item.filePath).delete() }
            item.mediaStoreUri?.let { uriStr ->
                runCatching {
                    appContext.contentResolver.delete(Uri.parse(uriStr), null, null)
                }
            }
        }
    }

    fun findById(context: Context, id: String): RecordingItem? {
        ensureLoaded(context)
        return _recordings.value.firstOrNull { it.id == id }
    }

    private fun exportToMediaStore(
        context: Context,
        sourceFile: File,
        createdAtMillis: Long,
    ): String? {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, sourceFile.name)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.DATE_ADDED, createdAtMillis / 1000L)
                put(MediaStore.Audio.Media.DATE_TAKEN, createdAtMillis)
                put(
                    MediaStore.Audio.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_RECORDINGS}/QuickRec",
                )
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            }
            val publishValues = ContentValues().apply {
                put(MediaStore.Audio.Media.IS_PENDING, 0)
            }
            resolver.update(uri, publishValues, null, null)
            uri.toString()
        }.getOrNull()
    }

    private fun loadMetaLocked(context: Context): List<RecordingItem> {
        val file = File(context.filesDir, META_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        RecordingItem(
                            id = obj.getString("id"),
                            fileName = obj.getString("fileName"),
                            filePath = obj.getString("filePath"),
                            createdAtMillis = obj.getLong("createdAtMillis"),
                            durationMillis = obj.getLong("durationMillis"),
                            micName = obj.optString("micName").ifEmpty { "本体マイク" },
                            mediaStoreUri = obj.optString("mediaStoreUri").ifEmpty { null },
                            uploadStatus = UploadStatus.fromId(obj.optString("uploadStatus")),
                            uploadMessage = obj.optString("uploadMessage").ifEmpty { null },
                            transcript = obj.optString("transcript").ifEmpty { null },
                            transcriptEngine = obj.optString("transcriptEngine").ifEmpty { null },
                            transcriptElapsedMs = obj.optLong("transcriptElapsedMs", -1L).let { if (it >= 0L) it else null },
                            lastSharedTarget = obj.optString("lastSharedTarget").ifEmpty { null },
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveMetaLocked(context: Context, items: List<RecordingItem>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("fileName", item.fileName)
                    put("filePath", item.filePath)
                    put("createdAtMillis", item.createdAtMillis)
                    put("durationMillis", item.durationMillis)
                    put("micName", item.micName)
                    put("mediaStoreUri", item.mediaStoreUri ?: "")
                    put("uploadStatus", item.uploadStatus.id)
                    put("uploadMessage", item.uploadMessage ?: "")
                    put("transcript", item.transcript ?: "")
                    put("transcriptEngine", item.transcriptEngine ?: "")
                    put("transcriptElapsedMs", item.transcriptElapsedMs ?: -1L)
                    put("lastSharedTarget", item.lastSharedTarget ?: "")
                },
            )
        }
        File(context.filesDir, META_FILE).writeText(array.toString())
    }
}
