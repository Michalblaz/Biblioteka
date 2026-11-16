package org.example.project.feature.library

import androidx.compose.runtime.Composable

/** Android system-back integration, ignored on desktop. */
@Composable
internal expect fun LibraryBackHandler(enabled: Boolean, onBack: () -> Unit)
