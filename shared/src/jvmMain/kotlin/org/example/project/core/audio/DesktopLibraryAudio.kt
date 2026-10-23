package org.example.project.core.audio

import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine

actual fun createLibraryAudioPlayer(): LibraryAudioPlayer = DesktopLibraryAudioPlayer()

private class DesktopLibraryAudioPlayer : LibraryAudioPlayer {
    private class Session(val alive: AtomicBoolean, val thread: Thread)
    @Volatile private var session: Session? = null

    @Synchronized
    override fun play(mode: LibraryAudioMode, volume: Int) {
        stop()
        if (mode == LibraryAudioMode.SILENT || volume <= 0) return
        val alive = AtomicBoolean(true)
        val thread = Thread({
            var line: SourceDataLine? = null
            try {
                val format = AudioFormat(AUDIO_RATE.toFloat(), 16, 1, true, false)
                val output = AudioSystem.getSourceDataLine(format)
                line = output
                output.open(format, AUDIO_CHUNK * 8)
                output.start()
                val imported = runCatching {
                    loadUserAudio(mode)?.let(::parseUserWav)
                }.getOrNull()
                var position = 0L
                while (alive.get() && !Thread.currentThread().isInterrupted &&
                    (imported?.let { mode == LibraryAudioMode.AMBIENT ||
                        position < it.size.toLong() } ?: !libraryAudioFinished(mode, position))) {
                    val samples = if (imported != null) {
                        customAudioChunk(imported, mode, position, AUDIO_CHUNK, volume)
                    } else makeLibraryAudio(mode, position, AUDIO_CHUNK, volume)
                    if (samples.isEmpty()) break
                    val bytes = ByteArray(samples.size * 2)
                    for (i in samples.indices) {
                        val sample = samples[i].toInt()
                        bytes[i * 2] = (sample and 0xff).toByte()
                        bytes[i * 2 + 1] = (sample shr 8).toByte()
                    }
                    var written = 0
                    while (written < bytes.size && alive.get()) {
                        val count = output.write(bytes, written, bytes.size - written)
                        if (count <= 0) break
                        written += count
                    }
                    position += AUDIO_CHUNK
                }
            } catch (_: Exception) {
                // Audio hardware is optional: the library must work without speakers.
            } finally {
                runCatching { line?.stop() }
                runCatching { line?.flush() }
                runCatching { line?.close() }
            }
        }, "Biblioteka-Audio").apply { isDaemon = true }
        session = Session(alive, thread)
        thread.start()
    }

    @Synchronized
    override fun stop() {
        val old = session
        session = null
        old?.alive?.set(false)
        old?.thread?.interrupt()
    }

    override fun close() = stop()
}
