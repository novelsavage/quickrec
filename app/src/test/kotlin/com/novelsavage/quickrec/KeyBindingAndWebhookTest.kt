package com.novelsavage.quickrec

import android.media.AudioDeviceInfo
import com.novelsavage.quickrec.data.AudioInputOption
import com.novelsavage.quickrec.data.KeyBinding
import com.novelsavage.quickrec.data.MicPreference
import com.novelsavage.quickrec.data.RecordingFormatters
import com.novelsavage.quickrec.data.SttEngine
import com.novelsavage.quickrec.recording.AudioInputMonitor
import com.novelsavage.quickrec.recording.RelativeAmplitudeMeter
import com.novelsavage.quickrec.stt.AudioDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class KeyBindingAndWebhookTest {

    @Test
    fun `matches by keyCode when keyCode is non-zero`() {
        val binding = KeyBinding(keyCode = 289, scanCode = 766, label = "Special Key")
        assertTrue(binding.matches(eventKeyCode = 289, eventScanCode = 766))
        assertTrue(binding.matches(eventKeyCode = 289, eventScanCode = 0))
        assertFalse(binding.matches(eventKeyCode = 24, eventScanCode = 766))
    }

    @Test
    fun `matches by scanCode when keyCode is zero for Nothing Essential Key`() {
        val binding = KeyBinding(keyCode = 0, scanCode = 766, label = "Essential Key")
        assertTrue(binding.matches(eventKeyCode = 0, eventScanCode = 766))
        assertFalse(binding.matches(eventKeyCode = 0, eventScanCode = 765))
        assertFalse(binding.matches(eventKeyCode = 24, eventScanCode = 766))
    }

    @Test
    fun `never matches when both keyCode and scanCode are zero`() {
        val binding = KeyBinding(keyCode = 0, scanCode = 0, label = "Empty")
        assertFalse(binding.matches(eventKeyCode = 0, eventScanCode = 0))
    }

    @Test
    fun `formatDuration and formatMinutesSeconds format properly`() {
        assertEquals("00:00", RecordingFormatters.formatDuration(0L))
        assertEquals("00:05", RecordingFormatters.formatDuration(5_400L))
        assertEquals("01:05", RecordingFormatters.formatMinutesSeconds(65_000L))
        assertEquals("1:01:01", RecordingFormatters.formatMinutesSeconds(3_661_000L))
    }

    @Test
    fun `buildRecordingFileName generates expected prefix and extension`() {
        val name = RecordingFormatters.buildRecordingFileName(1_765_094_400_000L)
        assertTrue(name.startsWith("QuickRec_"))
        assertTrue(name.endsWith(".m4a"))
        assertEquals(28, name.length)
    }

    @Test
    fun `buildAuthorizationHeader adds Bearer only when missing`() {
        assertNull(RecordingFormatters.buildAuthorizationHeader("   "))
        assertEquals(
            "Bearer secret-123",
            RecordingFormatters.buildAuthorizationHeader("secret-123"),
        )
        assertEquals(
            "Bearer already-prefixed",
            RecordingFormatters.buildAuthorizationHeader("Bearer already-prefixed"),
        )
        assertEquals(
            "Token custom-abc",
            RecordingFormatters.buildAuthorizationHeader("Token custom-abc"),
        )
    }

    @Test
    fun `MicPreference fromId falls back to AUTO`() {
        assertEquals(MicPreference.AUTO, MicPreference.fromId(null))
        assertEquals(MicPreference.AUTO, MicPreference.fromId("unknown"))
        assertEquals(MicPreference.BUILTIN, MicPreference.fromId("builtin"))
        assertEquals(MicPreference.BLUETOOTH, MicPreference.fromId("bluetooth"))
        assertEquals(MicPreference.EXTERNAL, MicPreference.fromId("external"))
    }

    @Test
    fun `resolveDisplayOption prioritizes external then bluetooth then builtin in AUTO`() {
        val builtin = AudioInputOption(1, "本体マイク", MicPreference.BUILTIN, AudioDeviceInfo.TYPE_BUILTIN_MIC, false)
        val bt = AudioInputOption(2, "Nothing Ear (a)", MicPreference.BLUETOOTH, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, true)
        val usb = AudioInputOption(3, "USB Mic", MicPreference.EXTERNAL, AudioDeviceInfo.TYPE_USB_DEVICE, true)

        assertEquals(usb, AudioInputMonitor.resolveDisplayOption(listOf(builtin, bt, usb), MicPreference.AUTO))
        assertEquals(bt, AudioInputMonitor.resolveDisplayOption(listOf(builtin, bt), MicPreference.AUTO))
        assertEquals(builtin, AudioInputMonitor.resolveDisplayOption(listOf(builtin), MicPreference.AUTO))

        assertEquals(builtin, AudioInputMonitor.resolveDisplayOption(listOf(builtin, bt), MicPreference.BUILTIN))
        assertEquals(bt, AudioInputMonitor.resolveDisplayOption(listOf(builtin, bt), MicPreference.BLUETOOTH))
        assertEquals(builtin, AudioInputMonitor.resolveDisplayOption(listOf(builtin), MicPreference.BLUETOOTH))
    }

    @Test
    fun `RelativeAmplitudeMeter stays quiet in silence, responds to speech, and decays quickly`() {
        val meter = RelativeAmplitudeMeter()
        var silenceLevel = 0f
        repeat(15) {
            silenceLevel = meter.process(40)
        }
        assertTrue("Silence should stay < 0.05, got $silenceLevel", silenceLevel < 0.05f)

        var speechPeak = 0f
        repeat(8) {
            speechPeak = maxOf(speechPeak, meter.process(1400))
        }
        assertTrue("Normal speech (1400) should exceed 0.50, got $speechPeak", speechPeak > 0.50f)

        var postSilence = 1f
        repeat(10) {
            postSilence = meter.process(40)
        }
        assertTrue("Post-speech silence should decay < 0.05, got $postSilence", postSilence < 0.05f)
    }

    @Test
    fun `RelativeAmplitudeMeter suppresses breath and mild room noise`() {
        val meter = RelativeAmplitudeMeter()
        repeat(12) { meter.process(40) }

        var breathPeak = 0f
        repeat(8) {
            breathPeak = maxOf(breathPeak, meter.process(120))
        }
        assertTrue("Breath/ambient sound (120) should stay < 0.15, got $breathPeak", breathPeak < 0.15f)
    }

    @Test
    fun `RelativeAmplitudeMeter preserves dynamic range across whisper, normal, and loud speech`() {
        val whisperMeter = RelativeAmplitudeMeter()
        repeat(12) { whisperMeter.process(40) }
        var whisperPeak = 0f
        repeat(8) { whisperPeak = maxOf(whisperPeak, whisperMeter.process(350)) }
        assertTrue("Whisper (350) should be in 0.15..0.45, got $whisperPeak", whisperPeak in 0.15f..0.45f)

        val normalMeter = RelativeAmplitudeMeter()
        repeat(12) { normalMeter.process(40) }
        var normalPeak = 0f
        repeat(8) { normalPeak = maxOf(normalPeak, normalMeter.process(1400)) }
        assertTrue("Normal speech (1400) should be in 0.50..0.85, got $normalPeak", normalPeak in 0.50f..0.85f)

        val loudMeter = RelativeAmplitudeMeter()
        repeat(12) { loudMeter.process(40) }
        var loudPeak = 0f
        repeat(8) { loudPeak = maxOf(loudPeak, loudMeter.process(4000)) }
        assertTrue("Loud speech (4000) should exceed 0.85, got $loudPeak", loudPeak > 0.85f)

        assertTrue(whisperPeak < normalPeak && normalPeak < loudPeak)
    }

    @Test
    fun `RelativeAmplitudeMeter holds smoothly across single zero dropout frames`() {
        val meter = RelativeAmplitudeMeter()
        repeat(10) { meter.process(40) }
        var speech = 0f
        repeat(6) {
            speech = meter.process(1400)
        }
        assertTrue("Expected elevated speech level before zero frame, got $speech", speech > 0.50f)

        val afterZero = meter.process(0)
        assertTrue("Single 0 dropout should not collapse level to zero, got $afterZero", afterZero > speech * 0.7f)
    }

    @Test
    fun `RelativeAmplitudeMeter resists sudden startup click or single impulse`() {
        val meter = RelativeAmplitudeMeter()
        repeat(6) { meter.process(40) }
        meter.process(25_000)

        var speechAfterImpulse = 0f
        repeat(8) {
            speechAfterImpulse = maxOf(speechAfterImpulse, meter.process(1400))
        }
        assertTrue(
            "Normal speech after impulse should remain > 0.50, got $speechAfterImpulse",
            speechAfterImpulse > 0.50f,
        )
    }

    @Test
    fun `RelativeAmplitudeMeter adapts to elevated ambient noise floor`() {
        val meter = RelativeAmplitudeMeter()
        var noisySilence = 0f
        repeat(20) {
            noisySilence = meter.process(250)
        }
        assertTrue("Elevated steady noise floor should settle < 0.08, got $noisySilence", noisySilence < 0.08f)

        var speechAboveNoise = 0f
        repeat(8) {
            speechAboveNoise = maxOf(speechAboveNoise, meter.process(2200))
        }
        assertTrue("Speech above noisy floor should exceed 0.50, got $speechAboveNoise", speechAboveNoise > 0.50f)
    }

    @Test
    fun `SttEngine fromId defaults to REAZON_JA and resolves variants`() {
        assertEquals(SttEngine.REAZON_JA, SttEngine.fromId(null))
        assertEquals(SttEngine.REAZON_JA, SttEngine.fromId("unknown"))
        assertEquals(SttEngine.REAZON_JA, SttEngine.fromId("reazon_ja"))
        assertEquals(SttEngine.SENSE_VOICE, SttEngine.fromId("sense_voice"))
        assertEquals(SttEngine.ANDROID_OS, SttEngine.fromId("android_os"))
        assertEquals(SttEngine.OFF, SttEngine.fromId("off"))
    }

    @Test
    fun `AudioDecoder resampleWithLowPass preserves 1kHz sine wave from 44100Hz to 16000Hz`() {
        val srcRate = 44_100
        val dstRate = 16_000
        val durationSec = 0.2
        val count = (srcRate * durationSec).toInt()
        val input = List(count) { i ->
            (0.5 * sin(2.0 * PI * 1000.0 * i / srcRate)).toFloat()
        }
        val resampled = AudioDecoder.resampleWithLowPass(input, srcRate, dstRate)
        val expectedLen = (count.toDouble() / (srcRate.toDouble() / dstRate.toDouble())).toInt()
        assertTrue("Expected ~${expectedLen} samples, got ${resampled.size}", abs(resampled.size - expectedLen) <= 2)

        val peak = resampled.maxOf { abs(it) }
        assertTrue("Expected preserved ~0.5 sine peak, got $peak", peak in 0.42f..0.55f)
    }

    @Test
    fun `AudioDecoder normalizeAndPad pads silence and gently boosts quiet speech without boosting pure noise`() {
        val sampleRate = 16_000
        val expectedPad = (sampleRate * 35L / 100L).toInt()
        val quietSpeech = FloatArray(1600) { i ->
            if (i in 200..800) 0.10f else 0f
        }
        val normalized = AudioDecoder.normalizeAndPad(quietSpeech, sampleRate)
        assertEquals(quietSpeech.size + expectedPad * 2, normalized.size)
        assertEquals(0f, normalized.first(), 1e-6f)
        assertEquals(0f, normalized.last(), 1e-6f)
        val newPeak = normalized.maxOf { abs(it) }
        assertTrue("Quiet speech (0.10) should be boosted toward 0.40, got $newPeak", newPeak in 0.38f..0.42f)

        val nearSilence = FloatArray(1600) { 0.005f }
        val silenceOut = AudioDecoder.normalizeAndPad(nearSilence, sampleRate)
        val silencePeak = silenceOut.maxOf { abs(it) }
        assertTrue("Pure background noise (0.005) should not be amplified, got $silencePeak", silencePeak < 0.01f)
    }
}
