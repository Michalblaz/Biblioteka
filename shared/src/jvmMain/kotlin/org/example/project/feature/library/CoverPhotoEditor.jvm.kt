package org.example.project.feature.library

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberLibraryCoverEditor(
    onEdited: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): (ByteArray) -> Unit = onEdited
