package org.example.project.core.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
private val idPattern = Regex("[a-fA-F0-9-]{36}")

private fun coverDirectory(): File {
    val appData = System.getenv("LOCALAPPDATA")
    val root = if (appData.isNullOrBlank()) File(System.getProperty("user.home"), ".biblioteka")
               else File(appData, "Biblioteka")
    return File(root, "covers")
}

actual suspend fun saveLibraryImage(bytes: ByteArray): String = withContext(Dispatchers.IO) {
    require(bytes.isNotEmpty() && bytes.size <= MAX_IMAGE_BYTES) { "Obraz może mieć maksymalnie 8 MB" }
    val dir = coverDirectory()
    check(dir.isDirectory || dir.mkdirs()) { "Nie można utworzyć katalogu okładek" }
    val id = UUID.randomUUID().toString()
    File(dir, "$id.img").writeBytes(bytes)
    "cover:$id"
}

actual suspend fun saveSyncedLibraryImage(location: String, bytes: ByteArray) =
    withContext(Dispatchers.IO) {
        require(location.startsWith("cover:")) { "Nieprawidłowy identyfikator zdjęcia" }
        val id = location.removePrefix("cover:")
        require(idPattern.matches(id)) { "Nieprawidłowy identyfikator okładki" }
        require(bytes.size in 1..MAX_IMAGE_BYTES) { "Okładka może mieć maksymalnie 8 MB" }
        val dir = coverDirectory()
        check(dir.isDirectory || dir.mkdirs()) { "Nie można utworzyć katalogu okładek" }
        val target = File(dir, "$id.img")
        if (!target.isFile) {
            val staging = File.createTempFile("synced-", ".part", dir)
            try {
                staging.writeBytes(bytes)
                check(staging.renameTo(target) || target.isFile) {
                    "Nie można zapisać pobranej okładki"
                }
            } finally {
                staging.delete()
            }
        }
    }

actual suspend fun readLibraryImage(location: String): ByteArray? = withContext(Dispatchers.IO) {
    when {
        location.startsWith("cover:") -> {
            val id = location.removePrefix("cover:")
            if (!idPattern.matches(id)) return@withContext null
            File(coverDirectory(), "$id.img").takeIf {
                it.isFile && it.length() in 1..MAX_IMAGE_BYTES.toLong()
            }?.readBytes()
        }
        (location.startsWith("https://covers.openlibrary.org/b/") ||
            org.example.project.core.catalog.safeGoogleCoverUrl(location) == location) -> try {
            val connection = URL(location).openConnection() as HttpURLConnection
            connection.connectTimeout = 6000
            connection.readTimeout = 8000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "Biblioteka/0.1 (https://github.com/Michalblaz/Biblioteka)")
            try {
                if (connection.responseCode != 200 || connection.contentLengthLong > MAX_IMAGE_BYTES) null
                else connection.inputStream.use { it.readNBytes(MAX_IMAGE_BYTES + 1) }
                    .takeIf { it.size in 1..MAX_IMAGE_BYTES }
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) { null }
        else -> null
    }
}

@Composable
actual fun rememberLibraryCoverPicker(
    onPicked: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    return remember(scope, onPicked, onError) {
        {
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        val dialog = FileDialog(null as Frame?, "Wybierz okładkę", FileDialog.LOAD)
                        dialog.isVisible = true
                        val name = dialog.file ?: return@withContext null
                        val dir = dialog.directory ?: return@withContext null
                        val file = File(dir, name)
                        require(file.isFile && file.length() in 1..MAX_IMAGE_BYTES.toLong()) {
                            "Zdjęcie musi mieć maksymalnie 8 MB"
                        }
                        file.readBytes()
                    }
                    if (bytes != null) onPicked(bytes)
                } catch (e: Exception) {
                    onError(e.message ?: "Nie udało się odczytać okładki")
                }
            }
        }
    }
}

@Composable
actual fun rememberLibraryCoverCamera(
    onPicked: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): (() -> Unit)? = null

@Composable
actual fun rememberLibraryIsbnScanner(
    onScanned: (String) -> Unit,
    onError: (String) -> Unit,
): (() -> Unit)? = null
