package org.example.project.core.catalog

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Bundled ML Kit Latin recognizer: Polish text works offline after installation. */
internal actual suspend fun recognizeCoverText(bytes: ByteArray): List<CoverTextLine> =
    withContext(Dispatchers.Default) {
        require(bytes.isNotEmpty() && bytes.size <= 8 * 1024 * 1024) {
            "Zdjęcie musi mieć maksymalnie 8 MB."
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Nieprawidłowe zdjęcie." }
        var sample = 1
        while (bounds.outWidth / sample > 2000 || bounds.outHeight / sample > 2400) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: error("Nie można odczytać zdjęcia.")
        val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            suspendCancellableCoroutine<List<CoverTextLine>> { continuation ->
                reader.process(image)
                    .addOnSuccessListener { result ->
                        val lines = result.textBlocks.flatMap { block ->
                            block.lines.map { line ->
                                CoverTextLine(
                                    text = line.text,
                                    height = line.boundingBox?.height() ?: 0,
                                    top = line.boundingBox?.top ?: 0,
                                )
                            }
                        }.sortedBy { it.top }
                        if (continuation.isActive) continuation.resume(lines)
                    }
                    .addOnFailureListener { error ->
                        if (continuation.isActive) continuation.resumeWithException(error)
                    }
            }
        } finally {
            reader.close()
            bitmap.recycle()
        }
    }
