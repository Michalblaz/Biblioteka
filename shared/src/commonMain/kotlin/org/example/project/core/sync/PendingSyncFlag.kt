package org.example.project.core.sync

/** Android-local indicator; sync payload and catalog schema remain unchanged. */
expect suspend fun loadPendingSyncFlag(): Boolean
expect suspend fun storePendingSyncFlag(pending: Boolean)
