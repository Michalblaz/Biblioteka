package org.example.project.core.sync

actual suspend fun loadPendingSyncFlag(): Boolean = false
actual suspend fun storePendingSyncFlag(pending: Boolean) = Unit
