package org.example.project.core.backup

import androidx.compose.runtime.Composable

/** OS file dialogs; no direct access to arbitrary local paths. */
@Composable expect fun rememberBackupSavePicker(
    onSaved: () -> Unit,
    onError: (String) -> Unit,
): (ByteArray) -> Unit

@Composable expect fun rememberBackupOpenPicker(
    onOpened: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit
