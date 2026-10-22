package org.example.project.core.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
actual fun rememberBackupSavePicker(
    onSaved: () -> Unit, onError: (String) -> Unit,
): (ByteArray) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pending = remember { mutableStateOf<ByteArray?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val content = pending.value
        pending.value = null
        if (uri != null && content != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(content) }
                        ?: error("Nie można zapisać kopii ZIP")
                }
                onSaved()
            } catch (e: Exception) {
                onError(e.message ?: "Nie udało się zapisać kopii")
            }
        }
    }
    return { bytes ->
        pending.value = bytes
        launcher.launch("Biblioteka-kopia.zip")
    }
}

@Composable
actual fun rememberBackupOpenPicker(
    onOpened: (ByteArray) -> Unit, onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: error("Nie można otworzyć kopii")
                    input.use { stream ->
                        val buffer = ByteArray(8192)
                        val out = ByteArrayOutputStream()
                        while (true) {
                            val n = stream.read(buffer)
                            if (n < 0) break
                            require(out.size() + n <= 240 * 1024 * 1024) { "Plik przekracza 240 MB" }
                            out.write(buffer, 0, n)
                        }
                        out.toByteArray()
                    }
                }
                onOpened(bytes)
            } catch (e: Exception) {
                onError(e.message ?: "Nie można odczytać kopii")
            }
        }
    }
    return { launcher.launch(arrayOf("application/zip", "application/octet-stream")) }
}
