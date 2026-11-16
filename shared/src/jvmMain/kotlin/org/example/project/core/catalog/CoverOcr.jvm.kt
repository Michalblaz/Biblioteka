package org.example.project.core.catalog

/** OCR is available on Android; desktop still supports title search. */
internal actual suspend fun recognizeCoverText(bytes: ByteArray): List<CoverTextLine> =
    emptyList()
