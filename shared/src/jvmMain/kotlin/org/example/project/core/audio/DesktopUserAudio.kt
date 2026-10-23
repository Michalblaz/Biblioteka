package org.example.project.core.audio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

private fun musicDir(): File {
    val appData = System.getenv("LOCALAPPDATA")
    val base = if (appData.isNullOrBlank()) File(System.getProperty("user.home"), ".biblioteka")
        else File(appData, "Biblioteka")
    return File(base, "music")
}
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
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
        }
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
    val scope = rememberCoroutineScope()
    return remember(scope, onPicked, onError) {
        {
            scope.launch {
                try {
                    val wav = withContext(Dispatchers.IO) {
                        val dialog = FileDialog(null as Frame?, "Wybierz nagranie WAV", FileDialog.LOAD)
                        dialog.setFilenameFilter { _, name -> name.endsWith(".wav", ignoreCase = true) }
                        dialog.isVisible = true
                        val filename = dialog.file ?: return@withContext null
                        val path = File(dialog.directory ?: return@withContext null, filename)
                        require(path.isFile && path.length() in 44..(5*1024*1024).toLong()) {
                            "Wybierz WAV do 5 MB."
                        }
                        path.readBytes()
                    }
                    if (wav != null) onPicked(wav)
                } catch (e: Exception) {
                    onError(e.message ?: "Nie udało się otworzyć muzyki")
                }
            }
        }
    }
}
