package org.example.project.core.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

private const val FILE_LIMIT = 160 * 1024 * 1024L

@Composable
actual fun rememberLibraryBackupExporter(
    onSaved: () -> Unit,
    onError: (String) -> Unit,
): (ByteArray) -> Unit {
    val scope = rememberCoroutineScope()
    val saved by rememberUpdatedState(onSaved)
    val failed by rememberUpdatedState(onError)
    return remember(scope) {
        { bytes: ByteArray ->
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val dialog = FileDialog(null as Frame?, "Zapisz kopię Biblioteki", FileDialog.SAVE)
                        dialog.file = "Biblioteka-kopia.zip"
                        dialog.isVisible = true
                        val selectedName = dialog.file
                        val dir = dialog.directory
                        if (selectedName != null && dir != null) {
                            val target = File(dir, selectedName)
                            require(bytes.size <= FILE_LIMIT) { "Kopia jest za duża" }
                            val temporary = File.createTempFile("biblioteka-", ".zip", target.parentFile)
                            try {
                                temporary.writeBytes(bytes)
                                java.nio.file.Files.move(temporary.toPath(), target.toPath(),
                                    java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                            } finally {
                                temporary.delete()
                            }
                            true
                        } else false
                    }.let { if (it) saved() }
                } catch (e: Exception) {
                    failed(e.message ?: "Błąd zapisu kopii")
                }
            }
        }
    }
}

@Composable
actual fun rememberLibraryBackupImporter(
    onLoaded: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val loaded by rememberUpdatedState(onLoaded)
    val failed by rememberUpdatedState(onError)
    return remember(scope) {
        {
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        val dialog = FileDialog(null as Frame?, "Wczytaj kopię Biblioteki", FileDialog.LOAD)
                        dialog.isVisible = true
                        val filename = dialog.file ?: return@withContext null
                        val dir = dialog.directory ?: return@withContext null
                        val file = File(dir, filename)
                        require(file.isFile && file.length() in 1..FILE_LIMIT) { "Zbyt duża kopia" }
                        file.readBytes()
                    }
                    if (bytes != null) loaded(bytes)
                } catch (e: Exception) {
                    failed(e.message ?: "Błąd odczytu kopii")
                }
            }
        }
    }
}
