package com.novelsavage.quickrec.stt

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.floor

data class DecodedPcm(
    val samples: FloatArray,
    val pcmFile: File,
    val sampleRate: Int = 16_000,
)

object AudioDecoder {
    private const val TARGET_SAMPLE_RATE = 16_000
    private const val TIMEOUT_US = 10_000L

    fun decodeTo16kMono(context: Context, audioFile: File): DecodedPcm {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val pcmFile = File.createTempFile("tmp_stt_", ".pcm", context.cacheDir)

        try {
            extractor.setDataSource(audioFile.absolutePath)
            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            require(audioTrackIndex >= 0 && trackFormat != null) {
                "音声トラックが見つかりません"
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)!!
            var srcSampleRate = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var srcChannels = trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(trackFormat, null, null, 0)
                start()
            }

            val rawMonoSamples = ArrayList<Float>(srcSampleRate * 8)
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inIdx,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inIdx,
                                0,
                                sampleSize,
                                extractor.sampleTime,
                                0,
                            )
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                when {
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val chunk = ByteArray(bufferInfo.size)
                            outBuf.get(chunk)
                            val shortBuf = ByteBuffer.wrap(chunk)
                                .order(ByteOrder.LITTLE_ENDIAN)
                                .asShortBuffer()
                            val channels = srcChannels.coerceAtLeast(1)
                            val frames = shortBuf.remaining() / channels
                            for (f in 0 until frames) {
                                var sum = 0f
                                for (ch in 0 until channels) {
                                    sum += shortBuf.get().toFloat() / 32_768f
                                }
                                rawMonoSamples.add((sum / channels).coerceIn(-1f, 1f))
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }

                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            val enc = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            require(enc == AudioFormat.ENCODING_PCM_16BIT) {
                                "非対応のPCM形式です ($enc)"
                            }
                        }
                    }
                }
            }

            val mono16k = resampleLinear(rawMonoSamples, srcSampleRate, TARGET_SAMPLE_RATE)
            writePcm16BitLe(pcmFile, mono16k)
            return DecodedPcm(
                samples = mono16k,
                pcmFile = pcmFile,
                sampleRate = TARGET_SAMPLE_RATE,
            )
        } catch (t: Throwable) {
            runCatching { pcmFile.delete() }
            throw t
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun resampleLinear(
        input: List<Float>,
        srcRate: Int,
        dstRate: Int,
    ): FloatArray {
        if (input.isEmpty()) return FloatArray(0)
        if (srcRate == dstRate || srcRate <= 0) {
            return FloatArray(input.size) { input[it] }
        }
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = ((input.size.toDouble() / ratio).toInt()).coerceAtLeast(1)
        val out = FloatArray(outLen)
        val lastIdx = input.lastIndex
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx0 = floor(pos).toInt().coerceIn(0, lastIdx)
            val idx1 = (idx0 + 1).coerceAtMost(lastIdx)
            val frac = (pos - idx0).toFloat()
            out[i] = input[idx0] * (1f - frac) + input[idx1] * frac
        }
        return out
    }

    private fun writePcm16BitLe(target: File, samples: FloatArray) {
        BufferedOutputStream(FileOutputStream(target)).use { out ->
            val bytes = ByteArray(2)
            for (sample in samples) {
                val pcmVal = (sample.coerceIn(-1f, 1f) * 32_767f).toInt().coerceIn(-32_768, 32_767)
                bytes[0] = (pcmVal and 0xFF).toByte()
                bytes[1] = ((pcmVal shr 8) and 0xFF).toByte()
                out.write(bytes)
            }
        }
    }
}
