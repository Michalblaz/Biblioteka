package org.example.project.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BookTrackingTest {
    @Test
    fun progressAndRatingValidation() {
        assertEquals(null, BookTracking().progressPercent)
        assertEquals(50, BookTracking(currentPage = 25, totalPages = 50).progressPercent)
        assertFailsWith<IllegalArgumentException> { BookTracking(currentPage = 51, totalPages = 50) }
        assertFailsWith<IllegalArgumentException> { BookTracking(rating = 6) }
        assertFailsWith<IllegalArgumentException> { BookTracking(currentPage = -1) }
    }
}
