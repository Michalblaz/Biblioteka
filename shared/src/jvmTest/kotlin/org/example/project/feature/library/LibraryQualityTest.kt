package org.example.project.feature.library

import org.example.project.core.model.BookEdition
import org.example.project.core.model.LibraryBook
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibraryQualityTest {
    private fun book(id: String, title: String, isbn: String?, author: String = "Autorka") =
        LibraryBook(
            id = id, title = title, authors = if (author.isBlank()) emptyList() else listOf(author),
            editions = listOf(BookEdition(id = "ed-$id", isbn13 = isbn)),
        )

    @Test fun isbn10AndEquivalent13SuggestDuplicateWithoutDeleting() {
        val items = listOf(
            book("a", "Pierwsze wydanie", "0306406152"),
            book("b", "Inne wydanie", "9780306406157"),
            book("c", "Książka trzecia", "9788324685849"),
        )
        val duplicates = findDuplicateSuggestions(items)
        assertEquals(1, duplicates.size)
        assertTrue(duplicates.single().exactIsbn)
        assertEquals(setOf("a", "b"), duplicates.single().books.map { it.id }.toSet())
    }

    @Test fun sameTitleDifferentAuthorsNotDuplicate() {
        val matches = findDuplicateSuggestions(
            listOf(book("a", "Świat", null, "A"), book("b", "Świat", null, "B"))
        )
        assertTrue(matches.isEmpty())
    }

    @Test fun missingMetadataIsReportedWithoutInventingFields() {
        val book = book("a", "Własna książka", null, "")
        val problems = findIncompleteBooks(listOf(book)).single()
        assertTrue("autor" in problems.missing)
        assertTrue("ISBN" in problems.missing)
        assertTrue("okładka" in problems.missing)
    }
}