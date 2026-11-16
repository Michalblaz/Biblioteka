package org.example.project.core.catalog

/** On-device text recognition. Photos never need to be uploaded for OCR. */
internal expect suspend fun recognizeCoverText(bytes: ByteArray): List<CoverTextLine>
