package org.example.project.core.sync

actual suspend fun loadPendingSyncFlag(): Boolean = false
actual suspend fun storePendingSyncFlag(pending: Boolean) = Unit

actual suspend fun loadLastSuccessfulSyncMillis(): Long = 0L
actual suspend fun storeLastSuccessfulSyncMillis(value: Long) = Unit
