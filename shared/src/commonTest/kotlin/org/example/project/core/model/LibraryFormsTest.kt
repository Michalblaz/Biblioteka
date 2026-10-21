package org.example.project.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LibraryFormsTest {
    @Test
    fun isbnAcceptsOptionalIsbn10AndIsbn13() {
        assertTrue(isValidIsbn(""))
        assertTrue(isValidIsbn("83-246-8584-9"))
        assertTrue(isValidIsbn("978-83-246-8584-9"))
        assertFalse(isValidIsbn("12345"))
        assertFalse(isValidIsbn("000-abc-456-7890"))
    }

    @Test
    fun authorsSeparatedBySemicolon() {
        val form = BookFormData(title = "Książka", author = "Pierwszy; Drugi ; ")
        assertEquals(listOf("Pierwszy", "Drugi"), form.authors())
    }
}
