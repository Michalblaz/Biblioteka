package org.example.project.core.audio

import kotlin.math.PI
import kotlin.math.sin

/** Audio is generated locally: no streaming, recordings or runtime downloads. */
enum class LibraryAudioMode { SILENT, OPENING, AMBIENT }

interface LibraryAudioPlayer {
    fun play(mode: LibraryAudioMode, volume: Int)
    fun stop()
    fun close()
}

expect fun createLibraryAudioPlayer(): LibraryAudioPlayer

internal const val AUDIO_RATE = 16000
internal const val AUDIO_CHUNK = 1024

private val harmony = arrayOf(
    doubleArrayOf(146.83, 174.61, 220.00), // D minor
    doubleArrayOf(116.54, 146.83, 174.61), // B-flat
    doubleArrayOf(130.81, 164.81, 196.00), // F
    doubleArrayOf(130.81, 164.81, 196.00), // C (soft suspended harmony)
)
private val melody = doubleArrayOf(
    440.00, 523.25, 587.33, 523.25,
    392.00, 440.00, 349.23, 392.00,
    440.00, 523.25, 659.25, 523.25,
    392.00, 349.23, 293.66, 349.23,
)

/**
 * Fixed, gentle arpeggio and warm pad, deliberately at a low amplitude.
 * Values are 16-bit mono PCM at 16 kHz on Android and Windows.
 */
internal fun makeLibraryAudio(
    mode: LibraryAudioMode,
    firstFrame: Long,
    frames: Int,
    volume: Int,
): ShortArray {
    val result = ShortArray(frames)
    if (mode == LibraryAudioMode.SILENT || volume <= 0) return result

    val overallGain = 0.18 * (volume.coerceIn(0, 100) / 100.0)
    for (i in 0 until frames) {
        val seconds = (firstFrame + i).toDouble() / AUDIO_RATE
        val sample = if (mode == LibraryAudioMode.OPENING) {
            val notes = doubleArrayOf(587.33, 698.46, 880.00, 783.99, 698.46)
            val beat = (seconds / 0.57).toInt()
            val note = notes[beat.coerceIn(0, notes.lastIndex)]
            val inBeat = seconds % 0.57
            val envelope = (1.0 - inBeat / 0.57).coerceIn(0.0, 1.0)
            val fade = (seconds / 0.35).coerceIn(0.0, 1.0) *
                ((3.65 - seconds) / 0.75).coerceIn(0.0, 1.0)
            fade * (
                0.49 * sin(2.0 * PI * note * seconds) * envelope * envelope +
                0.25 * sin(2.0 * PI * 293.66 * seconds) +
                0.20 * sin(2.0 * PI * 440.00 * seconds)
            )
        } else {
            val chordNumber = ((seconds / 8.0).toInt() % harmony.size)
            val chord = harmony[chordNumber]
            val chordPhase = seconds % 8.0
            val chordFade = (chordPhase / 0.6).coerceIn(0.0, 1.0) *
                ((8.0 - chordPhase) / 0.65).coerceIn(0.0, 1.0)
            val startFade = (seconds / 1.8).coerceIn(0.0, 1.0)
            val melodyBeat = ((seconds / 2.0).toInt() % melody.size)
            val notePhase = seconds % 2.0
            val noteFade = (notePhase / 0.14).coerceIn(0.0, 1.0) *
                ((2.0 - notePhase) / 0.70).coerceIn(0.0, 1.0)
            startFade * (
                chordFade * (
                    0.32 * sin(2.0 * PI * chord[0] * seconds) +
                    0.25 * sin(2.0 * PI * chord[1] * seconds) +
                    0.20 * sin(2.0 * PI * chord[2] * seconds)
                ) +
                0.16 * noteFade * sin(2.0 * PI * melody[melodyBeat] * seconds)
            )
        }
        result[i] = (sample * overallGain * Short.MAX_VALUE)
            .toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    return result
}

internal fun libraryAudioFinished(mode: LibraryAudioMode, frames: Long): Boolean =
    mode == LibraryAudioMode.OPENING && frames >= (3.7 * AUDIO_RATE).toLong()
