package org.example.project.core.media

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** Initialised when the Android application creates the library repository. */
object AndroidLibraryMediaContext {
    lateinit var app: Context
}

private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
private val idPattern = Regex("[a-fA-F0-9-]{36}")

actual suspend fun saveLibraryImage(bytes: ByteArray): String = withContext(Dispatchers.IO) {
    require(bytes.isNotEmpty() && bytes.size <= MAX_IMAGE_BYTES) { "Obraz może mieć maksymalnie 8 MB" }
    val id = UUID.randomUUID().toString()
    val dir = File(AndroidLibraryMediaContext.app.filesDir, "covers")
    check(dir.isDirectory || dir.mkdirs()) { "Nie można utworzyć katalogu okładek" }
    File(dir, "$id.img").writeBytes(bytes)
    "cover:$id"
}

actual suspend fun saveSyncedLibraryImage(location: String, bytes: ByteArray) =
    withContext(Dispatchers.IO) {
        require(location.startsWith("cover:")) { "Nieprawidłowy identyfikator zdjęcia" }
        val id = location.removePrefix("cover:")
        require(idPattern.matches(id)) { "Nieprawidłowy identyfikator okładki" }
        require(bytes.size in 1..MAX_IMAGE_BYTES) { "Okładka może mieć maksymalnie 8 MB" }
        val dir = File(AndroidLibraryMediaContext.app.filesDir, "covers")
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
            File(AndroidLibraryMediaContext.app.filesDir, "covers/$id.img")
                .takeIf { it.isFile && it.length() in 1..MAX_IMAGE_BYTES.toLong() }?.readBytes()
        }
        (location.startsWith("https://covers.openlibrary.org/b/") ||
            org.example.project.core.catalog.safeGoogleCoverUrl(location) == location) -> try {
            val connection = URL(location).openConnection() as HttpURLConnection
            connection.connectTimeout = 6000
            connection.readTimeout = 8000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "Biblioteka/0.1 (https://github.com/Michalblaz/Biblioteka)")
            try {
                if (connection.responseCode != 200 || (connection.contentLengthLong > MAX_IMAGE_BYTES)) null
                else connection.inputStream.use { it.readLimited(MAX_IMAGE_BYTES) }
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readNBytes(MAX_IMAGE_BYTES + 1) }
                        ?: throw IllegalArgumentException("Nie można odczytać zdjęcia")
                }
                require(bytes.size in 1..MAX_IMAGE_BYTES) { "Zdjęcie może mieć maksymalnie 8 MB" }
                onPicked(bytes)
            } catch (e: Exception) {
                onError(e.message ?: "Błąd odczytu zdjęcia")
            }
        }
    }
    return remember(launcher) { { launcher.launch("image/*") } }
}

@Composable
actual fun rememberLibraryIsbnScanner(
    onScanned: (String) -> Unit,
    onError: (String) -> Unit,
): (() -> Unit)? {
    val context = LocalContext.current
    val scanner = remember(context) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_CODE_128)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(context, options)
    }
    return {
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue.orEmpty().filter(Char::isDigit)
                if (raw.length == 13 && (raw.startsWith("978") || raw.startsWith("979"))) {
                    onScanned(raw)
                } else {
                    onError("To nie jest kod ISBN/EAN-13 książki (978 lub 979).")
                }
            }
            .addOnFailureListener { e ->
                onError(e.message ?: "Nie udało się uruchomić skanera. Sprawdź Usługi Google Play.")
            }
    }
}


private fun InputStream.readLimited(max: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        require(out.size() + read <= max) { "Zdjęcie jest zbyt duże (maks. 8 MB)" }
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
