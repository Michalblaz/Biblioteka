package org.example.project.feature.library

import org.example.project.core.model.*
import kotlin.test.Test
import kotlin.test.assertEquals

class InsightsTest {
    @Test
    fun countsOwnedCopiesAndFinishedTitlesSeparatelyFromEditions() {
        val first = LibraryBook(
            id = "a", title = "A", authors = listOf("Autorka"),
            editions = listOf(BookEdition("e1"), BookEdition("e2")),
            copies = listOf(BookCopy("c1", "e1"), BookCopy("c2", "e2",
                ownership = CopyOwnership.BORROWED)),
            tracking = BookTracking(readingStatus = ReadingStatus.FINISHED),
            seriesName = "Saga",
        )
        val second = LibraryBook(
            id = "b", title = "B", authors = listOf("Autorka"),
            tracking = BookTracking(isWishlisted = true),
            seriesName = "Saga",
        )
        val result = computeLibraryNumbers(listOf(first, second))
        assertEquals(2, result.uniqueTitles)
        assertEquals(2, result.editions)
        assertEquals(1, result.ownedCopies)
        assertEquals(1, result.finished)
        assertEquals(1, result.wishes)
        assertEquals(1, result.authors)
        assertEquals(1, result.series)
    }
}
