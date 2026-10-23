package org.example.project.core.audio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LibraryAudioTest {
    @Test
    fun volumeZeroAndSilenceProduceNoOutput() {
        assertTrue(makeLibraryAudio(LibraryAudioMode.AMBIENT, 0L, 256, 0).all { it.toInt() == 0 })
        assertTrue(makeLibraryAudio(LibraryAudioMode.SILENT, 0L, 256, 100).all { it.toInt() == 0 })
    }

    @Test
    fun scoresProduceQuietNonzeroPcm() {
        val intro = makeLibraryAudio(LibraryAudioMode.OPENING, AUDIO_RATE.toLong(), 256, 18)
        val ambient = makeLibraryAudio(LibraryAudioMode.AMBIENT, AUDIO_RATE.toLong(), 256, 18)
        assertTrue(intro.any { it.toInt() != 0 })
        assertTrue(ambient.any { it.toInt() != 0 })
        assertTrue(intro.all { kotlin.math.abs(it.toInt()) < 5000 })
        assertTrue(ambient.all { kotlin.math.abs(it.toInt()) < 5000 })
        assertEquals(256, intro.size)
    }

    @Test
    fun onlyOpeningScoreHasFiniteLength() {
        assertFalse(libraryAudioFinished(LibraryAudioMode.OPENING, AUDIO_RATE.toLong()))
        assertTrue(libraryAudioFinished(LibraryAudioMode.OPENING, (4 * AUDIO_RATE).toLong()))
        assertFalse(libraryAudioFinished(LibraryAudioMode.AMBIENT, Long.MAX_VALUE))
    }
}
