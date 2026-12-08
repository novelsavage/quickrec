package com.novelsavage.quickrec.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

sealed class WebhookResult {
    data class Success(val statusCode: Int, val message: String) : WebhookResult()
    data class Failure(val message: String) : WebhookResult()
}

object WebhookUploader {
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    suspend fun upload(
        urlString: String,
        authToken: String,
        fieldName: String,
        item: RecordingItem,
    ): WebhookResult = withContext(Dispatchers.IO) {
        val trimmedUrl = urlString.trim()
        if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
            return@withContext WebhookResult.Failure("URLは http:// または https:// で始まる必要があります")
        }

        val audioFile = File(item.filePath)
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext WebhookResult.Failure("音声ファイルが見つかりません")
        }

        val boundary = "QuickRecBoundary_${UUID.randomUUID().toString().replace("-", "")}"
        val cleanField = fieldName.trim().ifEmpty { "file" }.replace("\"", "")
        var conn: HttpURLConnection? = null

        return@withContext try {
            val url = URL(trimmedUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                doInput = true
                useCaches = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setChunkedStreamingMode(0)
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                setRequestProperty("Accept", "application/json, text/plain, */*")
                RecordingFormatters.buildAuthorizationHeader(authToken)?.let { authHeader ->
                    setRequestProperty("Authorization", authHeader)
                }
            }

            BufferedOutputStream(conn.outputStream).use { out ->
                fun writeTextPart(name: String, value: String) {
                    val header = buildString {
                        append("--").append(boundary).append("\r\n")
                        append("Content-Disposition: form-data; name=\"").append(name).append("\"\r\n\r\n")
                        append(value).append("\r\n")
                    }
                    out.write(header.toByteArray(Charsets.UTF_8))
                }

                writeTextPart("recorded_at", toIso8601(item.createdAtMillis))
                writeTextPart("duration_ms", item.durationMillis.toString())
                writeTextPart("source", "quickrec_android")
                if (!item.transcript.isNullOrBlank()) {
                    writeTextPart("transcript", item.transcript)
                }

                val fileHeader = buildString {
                    append("--").append(boundary).append("\r\n")
                    append("Content-Disposition: form-data; name=\"").append(cleanField)
                    append("\"; filename=\"").append(audioFile.name).append("\"\r\n")
                    append("Content-Type: audio/mp4\r\n\r\n")
                }
                out.write(fileHeader.toByteArray(Charsets.UTF_8))
                audioFile.inputStream().use { input ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                }
                out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bodySnippet = stream?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                reader.readText().trim().take(120)
            }.orEmpty()

            if (code in 200..299) {
                WebhookResult.Success(
                    statusCode = code,
                    message = if (bodySnippet.isNotEmpty()) "HTTP $code ($bodySnippet)" else "HTTP $code",
                )
            } else {
                WebhookResult.Failure(
                    message = if (bodySnippet.isNotEmpty()) "HTTP $code: $bodySnippet" else "HTTP $code",
                )
            }
        } catch (e: Exception) {
            WebhookResult.Failure(e.message ?: "送信に失敗しました")
        } finally {
            conn?.disconnect()
        }
    }

    private fun toIso8601(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMillis))
    }
}
