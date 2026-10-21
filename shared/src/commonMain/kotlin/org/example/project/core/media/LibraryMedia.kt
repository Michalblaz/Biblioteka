package org.example.project.core.media

import androidx.compose.runtime.Composable

/**
 * cover:<UUID> refers to a private copied image, rather than an unstable file picker URI.
 * Network URLs are only loaded from Open Library's cover CDN.
 */
expect suspend fun readLibraryImage(location: String): ByteArray?
expect suspend fun saveLibraryImage(bytes: ByteArray): String

@Composable
expect fun rememberLibraryCoverPicker(
    onPicked: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit

/** Null on desktop: a USB barcode reader can still type into the ISBN input. */
@Composable
expect fun rememberLibraryIsbnScanner(
    onScanned: (String) -> Unit,
    onError: (String) -> Unit,
): (() -> Unit)?
