package org.example.project.core.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

@Composable
actual fun rememberBackupSavePicker(
    onSaved: () -> Unit, onError: (String) -> Unit,
): (ByteArray) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(scope, onSaved, onError) {
        { bytes: ByteArray ->
            scope.launch {
                try {
                    val done = withContext(Dispatchers.IO) {
                        val dialog = FileDialog(null as Frame?, "Zapisz kopię biblioteki", FileDialog.SAVE)
                        dialog.file = "Biblioteka-kopia.zip"
                        dialog.isVisible = true
                        val file = dialog.file ?: return@withContext false
                        val parent = dialog.directory ?: return@withContext false
                        val target = File(parent, file)
                        val temp = File.createTempFile("biblioteka-", ".zip.part", target.parentFile)
                        try {
                            temp.writeBytes(bytes)
                            try {
                                Files.move(temp.toPath(), target.toPath(),
                                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                                Files.move(temp.toPath(), target.toPath(),
                                    StandardCopyOption.REPLACE_EXISTING)
                            }
                        } finally { temp.delete() }
                        true
                    }
                    if (done) onSaved()
                } catch (e: Exception) { onError(e.message ?: "Błąd zapisu kopii") }
            }
        }
    }
}

@Composable
actual fun rememberBackupOpenPicker(
    onOpened: (ByteArray) -> Unit, onError: (String) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    return remember(scope, onOpened, onError) {
        {
            scope.launch {
                try {
                    val content = withContext(Dispatchers.IO) {
                        val dialog = FileDialog(null as Frame?, "Wybierz kopię Biblioteki ZIP", FileDialog.LOAD)
                        dialog.isVisible = true
                        val name = dialog.file ?: return@withContext null
                        val dir = dialog.directory ?: return@withContext null
                        val file = File(dir, name)
                        require(file.isFile && file.length() in 30..(240L * 1024 * 1024)) {
                            "Nieprawidłowy rozmiar kopii ZIP"
                        }
                        file.readBytes()
                    }
                    if (content != null) onOpened(content)
                } catch (e: Exception) { onError(e.message ?: "Błąd odczytu kopii") }
            }
        }
    }
}
