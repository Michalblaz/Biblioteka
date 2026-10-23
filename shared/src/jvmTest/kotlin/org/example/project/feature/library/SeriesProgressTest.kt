package org.example.project.feature.library

import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookEdition
import org.example.project.core.model.BookTracking
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.CopyOwnership
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SeriesProgressTest {
    private fun book(
        number: Int?,
        id: String,
        owned: Boolean = true,
        series: String = "Akademia Cienia",
    ) = LibraryBook(
        id = id,
        title = "Tom $id",
        authors = listOf("Autor"),
        seriesName = series,
        seriesOrder = number,
        editions = listOf(BookEdition(id = "edition-$id")),
        copies = if (owned) listOf(BookCopy(
            id = "copy-$id",
            editionId = "edition-$id",
            ownership = CopyOwnership.OWNED,
        )) else emptyList(),
        tracking = BookTracking(isWishlisted = !owned),
    )

    @Test fun gapsDoNotPretendSeriesEnded() {
        val current = calculateSeriesProgress(listOf(book(1, "1"), book(3, "3"))).single()
        assertEquals(listOf(1, 3), current.ownedVolumes)
        assertEquals(listOf(2), current.missingVolumes)
        assertNull(current.expectedTotal)
        assertFalse(current.totalVerified)
    }

    @Test fun explicitTotalExtendsGapRange() {
        val progress = calculateSeriesProgress(
            listOf(book(1, "1"), book(3, "3")),
            mapOf("akademia cienia" to 5),
        ).single()
        assertEquals(listOf(2, 4, 5), progress.missingVolumes)
        assertTrue(progress.totalVerified)
        assertEquals(5, progress.expectedTotal)
    }

    @Test fun wishlistedDoesNotCountAsOwned() {
        val p = calculateSeriesProgress(
            listOf(book(1, "owned"), book(2, "wished", owned = false), book(3, "owned3")),
        ).single()
        assertEquals(listOf(2), p.missingVolumes)
        assertEquals(listOf(2), p.wishlistedVolumes)
    }

    @Test fun twoEditionsAndMissingNumbersDoNotCreateInventedVolumes() {
        val p = calculateSeriesProgress(
            listOf(book(null, "unknown"), book(1, "a"), book(1, "b")),
        ).single()
        assertEquals(listOf(1), p.ownedVolumes)
        assertEquals(1, p.withoutNumber)
        assertEquals(emptyList(), p.missingVolumes)
    }
}
