package org.example.project.core.model

import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class IsbnChecksumTest {
    @Test fun checksBothKnownGoodFormats() {
        assertTrue(hasValidIsbnChecksum("978-0-306-40615-7"))
        assertTrue(hasValidIsbnChecksum("0-306-40615-2"))
    }

    @Test fun rejectsTypographicalScansButDoesNotBreakLegacyFieldShape() {
        assertFalse(hasValidIsbnChecksum("9780306406158"))
        assertFalse(hasValidIsbnChecksum("0306406153"))
        assertFalse(hasValidIsbnChecksum(""))
        assertTrue(isValidIsbn("9780306406158")) // old manually entered data still loads
    }
}
