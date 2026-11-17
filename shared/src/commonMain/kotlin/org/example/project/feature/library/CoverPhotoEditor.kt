package org.example.project.feature.library

import androidx.compose.runtime.Composable

/** Android offers a private editor; desktop keeps the original image picker. */
@Composable
internal expect fun rememberLibraryCoverEditor(
    onEdited: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): (ByteArray) -> Unit
