package org.example.project.core.sync

data class SyncDeletion(
    val bookId: String,
    val expectedHash: String,
    val deletedAt: Long,
)

data class SyncResolution(
    val bookId: String,
    val expectedRemoteHash: String,
    val chosenLocalHash: String,
)

data class SyncConflict(
    val bookId: String,
    val localTitle: String?,
    val remoteTitle: String?,
    val remoteDeleted: Boolean,
    val localDeleted: Boolean,
)

enum class SyncConflictChoice { KEEP_LOCAL, USE_REMOTE }

/** Distinct from a live book fingerprint, so an old version can't match a deletion. */
fun tombstoneFingerprint(deletion: SyncDeletion): String = "deleted:" + deletion.expectedHash
