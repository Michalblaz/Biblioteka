package org.example.project.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LibraryBookTest {
    private val first = BookEdition(id = "first", coverUrl = "cover-1.jpg")
    private val second = BookEdition(id = "second", coverUrl = "cover-2.jpg")

    @Test
    fun supportsDifferentEditionsAndMultipleCopies() {
        val book = LibraryBook(
            id = "book-1",
            title = "Test",
            authors = listOf("Autorka"),
            editions = listOf(first, second),
            copies = listOf(
                BookCopy(id = "c1", editionId = "first"),
                BookCopy(id = "c2", editionId = "first"),
                BookCopy(id = "c3", editionId = "second"),
            ),
        )
        assertEquals(2, book.editions.size)
        assertEquals(3, book.ownedCopyCount)
        assertEquals(2, book.copiesForEdition("first"))
        assertEquals(1, book.copiesForEdition("second"))
    }

    @Test
    fun selectsPrimaryEditionWithoutLosingOtherEditions() {
        val book = LibraryBook(
            id = "book-1", title = "Test", authors = emptyList(),
            editions = listOf(first, second), primaryEditionId = first.id,
        )
        val updated = book.withPrimaryEdition(second.id)
        assertEquals("cover-2.jpg", updated.primaryEdition?.coverUrl)
        assertEquals(2, updated.editions.size)
        assertEquals("cover-1.jpg", book.primaryEdition?.coverUrl)
    }

    @Test
    fun rejectsCopiesReferencingUnknownEdition() {
        assertFailsWith<IllegalArgumentException> {
            LibraryBook(
                id = "book-1", title = "Test", authors = emptyList(),
                editions = listOf(first),
                copies = listOf(BookCopy(id = "c1", editionId = "missing")),
            )
        }
    }

    @Test
    fun rejectsUnknownPrimaryEdition() {
        val book = LibraryBook(
            id = "book-1", title = "Test", authors = emptyList(),
            editions = listOf(first, second),
        )
        assertFailsWith<IllegalArgumentException> {
            book.withPrimaryEdition("unknown")
        }
    }
}
