package org.example.project.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.compose.runtime.mutableStateOf
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import org.example.project.core.model.hasValidIsbnChecksum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.ByteArrayOutputStream
import java.io.IOException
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
actual fun rememberLibraryCoverCamera(
    onPicked: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): (() -> Unit)? {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tempFile = remember { mutableStateOf<File?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val photo = tempFile.value
        tempFile.value = null
        if (success && photo != null) {
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) { compressCoverPhoto(photo) }
                    onPicked(bytes)
                } catch (e: Exception) {
                    onError(e.message ?: "Nie udało się zapisać zdjęcia okładki")
                } finally {
                    photo.delete()
                }
            }
        } else {
            photo?.delete()
        }
    }
    return remember(launcher, context) {
        {
            try {
                val folder = File(context.cacheDir, "camera-covers")
                check(folder.isDirectory || folder.mkdirs()) { "Nie można otworzyć aparatu" }
                val image = File.createTempFile("cover-", ".jpg", folder)
                tempFile.value = image
                val uri: Uri = FileProvider.getUriForFile(
                    context, context.packageName + ".fileprovider", image,
                )
                launcher.launch(uri)
            } catch (e: Exception) {
                tempFile.value?.delete()
                tempFile.value = null
                onError(e.message ?: "Nie można uruchomić aparatu")
            }
        }
    }
}

private fun compressCoverPhoto(photo: File): ByteArray {
    require(photo.isFile && photo.length() > 0) { "Nie udało się zrobić zdjęcia" }
    val dimensions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(photo.absolutePath, dimensions)
    require(dimensions.outWidth > 0 && dimensions.outHeight > 0) { "Nieprawidłowe zdjęcie" }
    val options = BitmapFactory.Options()
    var sample = 1
    while (dimensions.outWidth / sample > 1800 || dimensions.outHeight / sample > 2400) {
        sample *= 2
    }
    options.inSampleSize = sample
    val decoded = BitmapFactory.decodeFile(photo.absolutePath, options)
        ?: throw IOException("Nie można odczytać zdjęcia")
    return try {
        val output = ByteArrayOutputStream()
        require(decoded.compress(Bitmap.CompressFormat.JPEG, 84, output)) {
            "Nie udało się zapisać zdjęcia"
        }
        output.toByteArray().also {
            require(it.size in 1..MAX_IMAGE_BYTES) { "Zdjęcie jest zbyt duże" }
        }
    } finally {
        decoded.recycle()
    }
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
                    if (hasValidIsbnChecksum(raw)) onScanned(raw)
                    else onError("Kod ma błędną cyfrę kontrolną. Spróbuj zeskanować ponownie.")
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
