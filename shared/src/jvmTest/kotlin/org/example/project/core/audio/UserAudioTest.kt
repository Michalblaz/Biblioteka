package org.example.project.core.audio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class UserAudioTest {
    private fun makeWave(count: Int = 320): ByteArray {
        val bytes = ByteArray(44 + count * 2)
        fun put32(i: Int, value: Int) {
            for (b in 0..3) bytes[i+b] = (value shr (8*b)).toByte()
        }
        fun put16(i: Int, value: Int) {
            for (b in 0..1) bytes[i+b] = (value shr (8*b)).toByte()
        }
        fun ascii(i: Int, str: String) {
            str.forEachIndexed { j, c -> bytes[i+j] = c.code.toByte() }
        }
        ascii(0, "RIFF"); put32(4, bytes.size-8); ascii(8, "WAVE")
        ascii(12, "fmt ");put32(16, 16);put16(20, 1);put16(22, 1)
        put32(24, AUDIO_RATE);put32(28, AUDIO_RATE*2);put16(32, 2);put16(34, 16)
        ascii(36, "data");put32(40, count*2)
        for (i in 0 until count) put16(44+i*2, i*50)
        return bytes
    }
    @Test fun readValidWav() {
        val samples = parseUserWav(makeWave())
        assertEquals(320, samples.size)
        assertEquals(0, samples[0].toInt())
        assertEquals(500, samples[10].toInt())
    }
    @Test fun avoidInvalidAudio() {
        val b = makeWave()
        b[24] = 1 // sample rate does not match 16000
        assertFailsWith<IllegalArgumentException> { parseUserWav(b) }
    }
    @Test fun ambientLoopsAndOpeningStops() {
        val samples = parseUserWav(makeWave())
        val sound = customAudioChunk(samples, LibraryAudioMode.AMBIENT, 319, 3, 100)
        assertEquals(samples[319], sound[0])
        assertEquals(samples[0], sound[1])
        assertEquals(1, customAudioChunk(samples, LibraryAudioMode.OPENING, 319, 100, 100).size)
        assertTrue(customAudioChunk(samples, LibraryAudioMode.OPENING, 320, 100, 100).isEmpty())
    }
}
