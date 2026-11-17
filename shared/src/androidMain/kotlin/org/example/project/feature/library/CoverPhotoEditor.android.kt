package org.example.project.feature.library

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

private fun editCoverBitmap(
    bytes: ByteArray,
    rotation: Int,
    zoom: Float,
    panX: Float,
    panY: Float,
    straightenTop: Float,
): Bitmap {
    require(bytes.isNotEmpty() && bytes.size <= 8 * 1024 * 1024) {
        "Zdjęcie musi mieć maksymalnie 8 MB."
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Nieprawidłowe zdjęcie." }
    var sample = 1
    while (bounds.outWidth / sample > 1800 || bounds.outHeight / sample > 2400) sample *= 2
    val source = BitmapFactory.decodeByteArray(
        bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample },
    ) ?: error("Nie można odczytać zdjęcia.")

    val oriented = if (rotation == 0) source else {
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
    val ratio = 0.73f
    val regionWidth = min(oriented.width.toFloat(), oriented.height * ratio) / zoom
    val regionHeight = regionWidth / ratio
    val left = (oriented.width - regionWidth).coerceAtLeast(0f) * panX
    val top = (oriented.height - regionHeight).coerceAtLeast(0f) * panY
    val inset = regionWidth * straightenTop.coerceIn(0f, 0.3f)
    val src = floatArrayOf(
        left + inset, top,
        left + regionWidth - inset, top,
        left + regionWidth, top + regionHeight,
        left, top + regionHeight,
    )
    val outWidth = 730
    val outHeight = 1000
    val dst = floatArrayOf(
        0f, 0f, outWidth.toFloat(), 0f,
        outWidth.toFloat(), outHeight.toFloat(),
        0f, outHeight.toFloat(),
    )
    val transform = Matrix().apply {
        check(setPolyToPoly(src, 0, dst, 0, 4)) { "Nie można skorygować perspektywy." }
    }
    val result = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
    Canvas(result).drawBitmap(
        oriented, transform,
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
    )
    if (oriented !== source) oriented.recycle()
    source.recycle()
    return result
}

@Composable
internal actual fun rememberLibraryCoverEditor(
    onEdited: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): (ByteArray) -> Unit {
    val scope = rememberCoroutineScope()
    var imageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var rotation by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0.5f) }
    var panY by remember { mutableFloatStateOf(0.5f) }
    var perspective by remember { mutableFloatStateOf(0f) }
    var saving by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val preview by produceState<Bitmap?>(
        initialValue = null, imageBytes, rotation, zoom, panX, panY, perspective,
    ) {
        value = imageBytes?.let { bytes ->
            withContext(Dispatchers.Default) {
                runCatching {
                    editCoverBitmap(bytes, rotation, zoom, panX, panY, perspective)
                }.getOrNull()
            }
        }
    }

    if (imageBytes != null) {
        AlertDialog(
            onDismissRequest = { if (!saving) imageBytes = null },
            title = { Text("Dopasuj okładkę") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 525.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Przytnij zdjęcie do kształtu okładki. Oryginał pozostanie bez zmian.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (preview != null) {
                        Image(
                            bitmap = preview!!.asImageBitmap(),
                            contentDescription = "Podgląd skadrowanej okładki",
                            modifier = Modifier.fillMaxWidth().height(230.dp),
                            contentScale = ContentScale.Fit,
                        )
                    } else LinearProgressIndicator(Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { rotation = (rotation + 270) % 360 }) {
                            Text("↶ 90°")
                        }
                        OutlinedButton(onClick = { rotation = (rotation + 90) % 360 }) {
                            Text("↷ 90°")
                        }
                    }
                    Text("Przybliż i przytnij", style = MaterialTheme.typography.labelMedium)
                    Slider(value = zoom, onValueChange = { zoom = it }, valueRange = 1f..2.1f)
                    Text("Przesuń poziomo", style = MaterialTheme.typography.labelMedium)
                    Slider(value = panX, onValueChange = { panX = it })
                    Text("Przesuń pionowo", style = MaterialTheme.typography.labelMedium)
                    Slider(value = panY, onValueChange = { panY = it })
                    Text("Wyprostuj perspektywę górnej krawędzi",
                        style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = perspective, onValueChange = { perspective = it },
                        valueRange = 0f..0.22f,
                    )
                    failure?.let {
                        Text(it, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !saving && preview != null,
                    onClick = {
                        val snapshot = imageBytes ?: return@TextButton
                        saving = true
                        failure = null
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.Default) {
                                    val bitmap = editCoverBitmap(
                                        snapshot, rotation, zoom, panX, panY, perspective,
                                    )
                                    try {
                                        ByteArrayOutputStream().use { stream ->
                                            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 87, stream))
                                            stream.toByteArray()
                                        }
                                    } finally { bitmap.recycle() }
                                }
                                imageBytes = null
                                onEdited(result)
                            } catch (e: Exception) {
                                failure = e.message ?: "Nie udało się przetworzyć zdjęcia."
                                onError(failure.orEmpty())
                            } finally { saving = false }
                        }
                    },
                ) { Text("Użyj zdjęcia") }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { imageBytes = null }) {
                    Text("Anuluj")
                }
            },
        )
    }

    return { bytes ->
        imageBytes = bytes
        rotation = 0
        zoom = 1f
        panX = 0.5f
        panY = 0.5f
        perspective = 0f
        failure = null
    }
}
