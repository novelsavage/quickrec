package com.novelsavage.quickrec

import android.media.AudioDeviceInfo
import com.novelsavage.quickrec.data.AudioInputOption
import com.novelsavage.quickrec.data.KeyBinding
import com.novelsavage.quickrec.data.MicPreference
import com.novelsavage.quickrec.data.RecordingFormatters
import com.novelsavage.quickrec.recording.AudioInputMonitor
import com.novelsavage.quickrec.recording.RelativeAmplitudeMeter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun `RelativeAmplitudeMeter stays quiet in silence, boosts soft speech, and settles back down`() {
        val meter = RelativeAmplitudeMeter()
        var silenceLevel = 0f
        repeat(20) {
            silenceLevel = meter.process(40)
        }
        assertTrue("Silence should stay near zero, got $silenceLevel", silenceLevel < 0.08f)

        var softSpeechPeak = 0f
        repeat(8) {
            softSpeechPeak = maxOf(softSpeechPeak, meter.process(1200))
        }
        assertTrue("Soft speech should boost > 0.5, got $softSpeechPeak", softSpeechPeak > 0.5f)

        var postSilence = 1f
        repeat(20) {
            postSilence = meter.process(40)
        }
        assertTrue("Post-speech silence should settle near zero, got $postSilence", postSilence < 0.08f)
    }
}
