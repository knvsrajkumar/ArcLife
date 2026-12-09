package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SoundRulesTest {

    @Test fun choicesRoundTrip() {
        val all = BuiltInTone.entries.map { SoundChoice.BuiltIn(it) } +
            listOf(SoundChoice.Silent, SoundChoice.PhoneDefault, SoundChoice.Phone("content://media/internal/audio/media/12", "Beacon"))
        all.forEach { assertEquals(it, SoundRules.decode(SoundRules.encode(it))) }
    }

    @Test fun badValuesFallBackToTheDefault() {
        assertEquals(SoundRules.DEFAULT, SoundRules.decode(null))
        assertEquals(SoundRules.DEFAULT, SoundRules.decode("builtin:nope"))
        assertEquals(SoundRules.DEFAULT, SoundRules.decode("phone:x|file:///sdcard/evil.mp3"))
    }

    @Test fun everySoundAndVibrationGetsItsOwnChannel() {
        val ids = (BuiltInTone.entries.map { SoundChoice.BuiltIn(it) } + SoundChoice.Silent).flatMap { c ->
            listOf(true, false).map { SoundRules.channelId(c, it) }
        }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it.startsWith(SoundRules.CHANNEL_PREFIX) })
        assertNotEquals(SoundRules.channelId(SoundRules.DEFAULT, true), "reminders")
    }

    @Test fun builtInTonesAreBundledWavFiles() {
        val raw = listOf(File("src/main/res/raw"), File("app/src/main/res/raw")).firstOrNull { it.isDirectory } ?: return
        BuiltInTone.entries.forEach { t ->
            val f = File(raw, t.id + ".wav")
            assertTrue("missing ${f.name}", f.isFile)
            val head = f.readBytes().copyOfRange(0, 12)
            assertEquals("RIFF", String(head, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(head, 8, 4, Charsets.US_ASCII))
            assertTrue(f.length() < 200_000)
        }
    }
}
