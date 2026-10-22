package org.example.project.core.backup

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val FILE_LIMIT = 160 * 1024 * 1024

@Composable
actual fun rememberLibraryBackupExporter(
    onSaved: () -> Unit,
    onError: (String) -> Unit,
): (ByteArray) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by rememberUpdatedState(onSaved)
    val failed by rememberUpdatedState(onError)
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val bytes = pending
        pending = null
        if (uri != null && bytes != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                        ?: error("Nie można zapisać pliku")
                }
                saved()
            } catch (e: Exception) { failed(e.message ?: "Błąd zapisu kopii") }
        }
    }
    return remember(launcher) {
        { bytes: ByteArray ->
            if (bytes.size > FILE_LIMIT) failed("Kopia przekracza 160 MB")
            else {
                pending = bytes
                launcher.launch("Biblioteka-kopia.zip")
            }
        }
    }
}

@Composable
actual fun rememberLibraryBackupImporter(
    onLoaded: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loaded by rememberUpdatedState(onLoaded)
    val failed by rememberUpdatedState(onError)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    val result = ByteArrayOutputStream()
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            require(result.size() + count <= FILE_LIMIT) { "Kopia jest za duża" }
                            result.write(buffer, 0, count)
                        }
                    } ?: error("Nie można otworzyć kopii")
                    result.toByteArray()
                }
                loaded(data)
            } catch (e: Exception) { failed(e.message ?: "Błąd odczytu kopii") }
        }
    }
    return remember(launcher) {
        { launcher.launch(arrayOf("application/zip", "application/octet-stream")) }
    }
}
