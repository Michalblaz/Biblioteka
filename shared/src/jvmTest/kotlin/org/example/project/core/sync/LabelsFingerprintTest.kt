package org.example.project.core.sync

import org.example.project.core.model.LibraryBook
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class LabelsFingerprintTest {
    @Test fun oldBooksKeepTheirHashAndRealLabelChangesAlterIt() {
        val book = LibraryBook(id = "book", title = "Stara", authors = listOf("A"))
        // Equivalent to the old v1 envelope before genres/tags existed.
        val oldEnvelope = encodeSyncSnapshot(SyncSnapshot(listOf(book), emptyList()))
            .replace("\"genres\":[],\"tags\":[],", "")
            .replaceFirst("\"version\":2,\"deletions\":[],\"resolutions\":[],",
                "\"version\":1,")
        assertEquals(stableSyncHash(oldEnvelope), bookSyncFingerprint(book))
        assertNotEquals(bookSyncFingerprint(book),
            bookSyncFingerprint(book.copy(tags = setOf("Przeczytane"))))
    }
}