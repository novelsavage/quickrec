package com.novelsavage.quickrec

import com.novelsavage.quickrec.data.KeyBinding
import com.novelsavage.quickrec.data.RecordingFormatters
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
    fun `formatDuration formats mm_ss and hh_mm_ss`() {
        assertEquals("00:00", RecordingFormatters.formatDuration(0L))
        assertEquals("00:05", RecordingFormatters.formatDuration(5_400L))
        assertEquals("01:05", RecordingFormatters.formatDuration(65_000L))
        assertEquals("1:01:01", RecordingFormatters.formatDuration(3_661_000L))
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
}
