package org.example.project.core.audio

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.project.core.media.AndroidLibraryMediaContext
import java.io.File

private fun musicDir(): File = File(AndroidLibraryMediaContext.app.filesDir, "music")
private fun musicFile(mode: LibraryAudioMode): File {
    require(mode != LibraryAudioMode.SILENT)
    return File(musicDir(), if (mode == LibraryAudioMode.OPENING) "opening.wav" else "ambient.wav")
}
actual fun storeUserAudio(mode: LibraryAudioMode, bytes: ByteArray) {
    parseUserWav(bytes)
    val target = musicFile(mode)
    check(target.parentFile.isDirectory || target.parentFile.mkdirs()) { "Nie można zapisać muzyki" }
    val temp = File.createTempFile("music-", ".part", target.parentFile)
    try {
        temp.writeBytes(bytes)
        if (!temp.renameTo(target)) temp.copyTo(target, overwrite = true)
    } finally { temp.delete() }
}
actual fun loadUserAudio(mode: LibraryAudioMode): ByteArray? = runCatching {
    musicFile(mode).takeIf { it.isFile && it.length() in 44..(5*1024*1024).toLong() }?.readBytes()
}.getOrNull()
actual fun hasUserAudio(mode: LibraryAudioMode): Boolean = loadUserAudio(mode) != null
actual fun removeUserAudio(mode: LibraryAudioMode) { musicFile(mode).delete() }

@Composable
actual fun rememberUserAudioPicker(
    onPicked: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val buffer = ByteArray(8192)
                        val out = java.io.ByteArrayOutputStream()
                        while (true) {
                            val size = stream.read(buffer)
                            if (size < 0) break
                            require(out.size() + size <= 5 * 1024 * 1024) { "Plik przekracza 5 MB." }
                            out.write(buffer, 0, size)
                        }
                        out.toByteArray()
                    } ?: throw IllegalArgumentException("Nie można odczytać pliku WAV")
                }
                onPicked(bytes)
            } catch (e: Exception) { onError(e.message ?: "Błąd odczytu WAV") }
        }
    }
    return remember(launcher) { { launcher.launch("*/*") } }
}
