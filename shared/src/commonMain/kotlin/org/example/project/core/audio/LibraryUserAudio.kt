package org.example.project.core.audio

import androidx.compose.runtime.Composable

/** Chosen WAVs are private local copies; no extra permissions after import. */
expect fun storeUserAudio(mode: LibraryAudioMode, bytes: ByteArray)
expect fun loadUserAudio(mode: LibraryAudioMode): ByteArray?
expect fun hasUserAudio(mode: LibraryAudioMode): Boolean
expect fun removeUserAudio(mode: LibraryAudioMode)

@Composable
expect fun rememberUserAudioPicker(
    onPicked: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit

private fun Int.u32(): Long = toLong() and 0xffffffffL

/** Strictly validate PCM16 / 16 kHz mono WAV so both native players agree. */
internal fun parseUserWav(bytes: ByteArray): ShortArray {
    require(bytes.size in 44..(5 * 1024 * 1024)) { "Plik WAV jest za duży lub pusty." }
    fun word(at: Int): Int = (bytes[at].toInt() and 255) or
        ((bytes[at + 1].toInt() and 255) shl 8)
    fun dword(at: Int): Int = word(at) or (word(at + 2) shl 16)
    fun tag(at: Int, label: String): Boolean =
        at + 4 <= bytes.size && (0..3).all { bytes[at + it].toInt() == label[it].code }
    require(tag(0, "RIFF") && tag(8, "WAVE")) { "Wybierz plik WAV." }
    var cursor = 12
    var format = false
    var start = -1
    var length = 0
    while (cursor + 8 <= bytes.size) {
        val size = dword(cursor + 4).u32()
        if (size > bytes.size.toLong() || cursor + 8L + size > bytes.size) break
        when {
            tag(cursor, "fmt ") -> {
                require(size >= 16) { "Nieprawidłowy format WAV." }
                require(word(cursor + 8) == 1 &&
                    word(cursor + 10) == 1 &&
                    dword(cursor + 12) == AUDIO_RATE &&
                    word(cursor + 22) == 16) {
                    "Obsługiwany format: WAV, mono, 16 kHz, PCM 16-bit."
                }
                format = true
            }
            tag(cursor, "data") -> {
                start = cursor + 8
                length = size.toInt()
            }
        }
        cursor = (cursor + 8L + size + (size and 1L)).toInt()
    }
    require(format && start >= 0 && length in 2..(AUDIO_RATE * 2 * 120) &&
        length % 2 == 0) { "Plik WAV jest nieprawidłowy lub za długi." }
    return ShortArray(length / 2) { i ->
        val p = start + 2 * i
        ((bytes[p].toInt() and 255) or (bytes[p + 1].toInt() shl 8)).toShort()
    }
}

internal fun customAudioChunk(
    clip: ShortArray,
    mode: LibraryAudioMode,
    firstFrame: Long,
    count: Int,
    volume: Int,
): ShortArray {
    if (clip.isEmpty()) return ShortArray(0)
    val remaining = if (mode == LibraryAudioMode.OPENING) {
        (clip.size.toLong() - firstFrame).coerceAtLeast(0L).coerceAtMost(count.toLong()).toInt()
    } else count
    val gain = volume.coerceIn(0, 100) / 100.0
    return ShortArray(remaining) { i ->
        val src = clip[((firstFrame + i) % clip.size).toInt()].toInt()
        (src * gain).toInt().coerceIn(-32768, 32767).toShort()
    }
}
