package org.example.project.core.sync

/** Android-local indicator; sync payload and catalog schema remain unchanged. */
expect suspend fun loadPendingSyncFlag(): Boolean
expect suspend fun storePendingSyncFlag(pending: Boolean)

/** Local timestamp of the most recent fully successful LAN merge. */
expect suspend fun loadLastSuccessfulSyncMillis(): Long
expect suspend fun storeLastSuccessfulSyncMillis(value: Long)
