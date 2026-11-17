package org.example.project.core.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.example.project.core.media.AndroidLibraryMediaContext

private const val PREFS = "biblioteka_sync_status"
private const val KEY = "pending_changes_v1"

actual suspend fun loadPendingSyncFlag(): Boolean = withContext(Dispatchers.IO) {
    AndroidLibraryMediaContext.app.getSharedPreferences(PREFS, 0).getBoolean(KEY, false)
}

actual suspend fun storePendingSyncFlag(pending: Boolean) = withContext(Dispatchers.IO) {
    AndroidLibraryMediaContext.app.getSharedPreferences(PREFS, 0)
        .edit().putBoolean(KEY, pending).commit()
    Unit
}

actual suspend fun loadLastSuccessfulSyncMillis(): Long = withContext(Dispatchers.IO) {
    AndroidLibraryMediaContext.app.getSharedPreferences(PREFS, 0)
        .getLong("last_successful_sync", 0L)
}
actual suspend fun storeLastSuccessfulSyncMillis(value: Long) = withContext(Dispatchers.IO) {
    AndroidLibraryMediaContext.app.getSharedPreferences(PREFS, 0)
        .edit().putLong("last_successful_sync", value).commit()
    Unit
}
