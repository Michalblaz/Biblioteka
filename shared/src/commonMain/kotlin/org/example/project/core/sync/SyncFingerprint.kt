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
    return stableSyncHash(encodeSyncSnapshot(SyncSnapshot(listOf(stable), emptyList())))
}

expect fun stableSyncHash(text: String): String
