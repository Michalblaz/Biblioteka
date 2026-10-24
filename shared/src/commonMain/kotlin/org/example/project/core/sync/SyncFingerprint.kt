package org.example.project.core.sync

import org.example.project.core.model.LibraryBook

/** Canonical contents of one book. Excludes device-local media bytes, retains stable cover IDs. */
fun bookSyncFingerprint(book: LibraryBook): String {
    val stable = book.copy(
        collectionIds = book.collectionIds.sorted().toSet(),
        editions = book.editions.sortedBy { it.id },
        copies = book.copies.sortedBy { it.id },
        loans = book.loans.sortedBy { it.id },
    )
    // M5.3 persisted SHA-256 of the version-1 envelope. Its encoding must
    // stay byte-identical after the wire protocol grows deletion/resolution fields,
    // otherwise every existing book would become a false conflict on upgrade.
    val envelope = encodeSyncSnapshot(SyncSnapshot(listOf(stable), emptyList()))
    // Preserve hashes for every legacy book without labels. New label fields
    // only influence fingerprints after the user actually sets them.
    val backwardsCompatible = envelope
        .replace("\"genres\":[],\"tags\":[],", "")
    val canonicalV1 = backwardsCompatible.replaceFirst(
        "\"version\":2,\"deletions\":[],\"resolutions\":[],",
        "\"version\":1,",
    )
    require(canonicalV1 != envelope) { "Unsupported fingerprint envelope" }
    return stableSyncHash(canonicalV1)
}

expect fun stableSyncHash(text: String): String
