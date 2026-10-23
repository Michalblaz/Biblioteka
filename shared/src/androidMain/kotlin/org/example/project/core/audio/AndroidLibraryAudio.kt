package org.example.project.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean

actual fun createLibraryAudioPlayer(): LibraryAudioPlayer = AndroidLibraryAudioPlayer()

private class AndroidLibraryAudioPlayer : LibraryAudioPlayer {
    private class Session(val alive: AtomicBoolean, val thread: Thread)
    @Volatile private var session: Session? = null

    @Synchronized
    override fun play(mode: LibraryAudioMode, volume: Int) {
        stop()
        if (mode == LibraryAudioMode.SILENT || volume <= 0) return
        val alive = AtomicBoolean(true)
        val thread = Thread({
            var track: AudioTrack? = null
            try {
                val minBuffer = AudioTrack.getMinBufferSize(
                    AUDIO_RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                if (minBuffer <= 0) return@Thread
                val built = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(AUDIO_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuffer, AUDIO_CHUNK * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track = built
                if (built.state != AudioTrack.STATE_INITIALIZED) return@Thread
                built.play()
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
                    var written = 0
                    while (written < samples.size && alive.get()) {
                        val count = built.write(samples, written, samples.size - written,
                            AudioTrack.WRITE_BLOCKING)
                        if (count <= 0) break
                        written += count
                    }
                    position += AUDIO_CHUNK
                }
            } catch (_: Exception) {
                // Audio is optional; unsupported or busy audio devices stay silent.
            } finally {
                runCatching { track?.pause() }
                runCatching { track?.flush() }
                runCatching { track?.release() }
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
