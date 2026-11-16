package org.example.project.feature.library

import org.example.project.core.catalog.IsbnLookupResult
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.BookEdition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BatchScannerTest {
    private fun candidate(isbn: String, title: String) = IsbnLookupResult(
        title = title, authors = "Autor", publisher = "Wydawnictwo",
        publicationYear = 2023, isbn = isbn, coverUrl = null
    )
    @Test
    fun unmatchedIsbnCanBeSavedUsingOnlyItsTitle() {
        val input = listOf(BatchBookCandidate(
            scannedIsbn = "9780306406157",
            editions = emptyList(),
            manualTitle = "Mój nieznany tytuł",
        ))
        val result = batchCandidatesToForms(input)
        assertEquals("Mój nieznany tytuł", result.single().title)
        assertEquals("9780306406157", result.single().isbn)
        assertEquals("", result.single().author)
    }

    @Test
    fun titleRecoveredBookRetainsPhysicalScannedIsbn() {
        val input = listOf(BatchBookCandidate(
            scannedIsbn = "9780306406157",
            editions = listOf(candidate("9788324076543", "Podobne wydanie")),
            recoveredFromTitle = true,
        ))
        val result = batchCandidatesToForms(input)
        assertEquals("9780306406157", result.single().isbn)
        assertEquals("Podobne wydanie", result.single().title)
    }

    @Test
    fun reviewChoiceDeterminesWhichEditionIsSaved() {
        val items = listOf(
            BatchBookCandidate("9780306406157", listOf(
                candidate("9780306406157", "Właściwa"),
                candidate("9788324076543", "Inne polskie wydanie"),
            ), selectedEdition = 1),
            BatchBookCandidate("9781234567890", listOf(
                candidate("9781234567890", "Niewybrana")
            ), included = false)
        )
        val out = batchCandidatesToForms(items)
        assertEquals(1, out.size)
        assertEquals("Inne polskie wydanie", out.single().title)
        assertEquals("9788324076543", out.single().isbn)
        assertEquals("9780306406157", canonicalBatchIsbn("978-0-306-40615-7"))
    }
}
