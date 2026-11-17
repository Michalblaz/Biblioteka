package org.example.project.feature.library

import org.example.project.core.catalog.IsbnLookupResult
import org.example.project.core.model.BookEdition
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.BookBinding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class MetadataEnrichmentTest {
    private fun book() = LibraryBook(
        id = "book-1",
        title = "Tajemnica w lesie",
        authors = listOf("Autorka"),
        description = "",
        genres = setOf("fantasy"),
        tags = setOf("moje"),
        collectionIds = setOf("shelf"),
        editions = listOf(
            BookEdition(
                id = "edition-1", isbn13 = "9780306406157",
                publisher = "Moje wydawnictwo",
                coverUrl = "cover:11111111-2222-3333-4444-555555555555",
                binding = BookBinding.HARD,
            ),
        ),
        primaryEditionId = "edition-1",
    )

    @Test fun enrichOnlyMissingFieldsForMatchingEdition() {
        val book = book()
        val result = IsbnLookupResult(
            title = book.title, authors = "Inny autor", publisher = "Nowe wydawnictwo",
            publicationYear = 2019, isbn = "9780306406157",
            coverUrl = "https://covers.openlibrary.org/b/id/1-L.jpg",
            description = "Uzupełniony opis", exactIsbn = true,
        )
        val changed = enrichedBookForm(book, result)
        assertEquals("Autorka", changed.author)
        assertEquals("Moje wydawnictwo", changed.publisher)
        assertEquals("cover:11111111-2222-3333-4444-555555555555", changed.coverUrl)
        assertEquals(2019, changed.publicationYear)
        assertEquals("Uzupełniony opis", changed.description)
        assertEquals(setOf("fantasy"), changed.genres)
        assertEquals(setOf("moje"), changed.tags)
        assertEquals(BookBinding.HARD, changed.binding)
        assertTrue("opis" in enrichmentChanges(book, changed))
    }

    @Test fun aTitleMatchCannotInventEditionSpecificData() {
        val book = book()
        val titleHit = IsbnLookupResult(
            title = book.title, authors = "Autorka", publisher = "Inne wydawnictwo",
            publicationYear = 2020, isbn = "9788324076543",
            coverUrl = null, exactIsbn = false,
        )
        val form = enrichedBookForm(book, titleHit)
        assertEquals(null, form.publicationYear)
        assertEquals("9780306406157", form.isbn)
        assertFalse("rok wydania" in enrichmentChanges(book, form))
    }
}
