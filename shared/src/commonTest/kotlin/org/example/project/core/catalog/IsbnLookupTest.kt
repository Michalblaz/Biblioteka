package org.example.project.core.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IsbnLookupTest {
    @Test
    fun parsesAvailableMetadataAndCover() {
        val json = """
            {"docs":[{"title":"Przykładowa książka",
                      "author_name":["A. Kowalska","B. Nowak"],
                      "publisher":["Przykładowe Wydawnictwo"],
                      "first_publish_year":2019,
                      "cover_i":123456}]}
        """.trimIndent()
        val result = parseOpenLibraryResponse(json, "9780000000001")
        assertEquals("Przykładowa książka", result?.title)
        assertEquals("A. Kowalska; B. Nowak", result?.authors)
        assertEquals("Przykładowe Wydawnictwo", result?.publisher)
        assertEquals(2019, result?.publicationYear)
        assertEquals("https://covers.openlibrary.org/b/id/123456-L.jpg?default=false", result?.coverUrl)
        assertEquals("9780000000001", result?.isbn)
    }

    @Test
    fun handlesNoResultsAndPartialMetadata() {
        assertNull(parseOpenLibraryResponse("""{"docs":[]}""", "9780000000001"))
        val partial = parseOpenLibraryResponse("""{"docs":[{"title":"Sam tytuł"}]}""", "9780000000001")
        assertEquals("Sam tytuł", partial?.title)
        assertEquals("", partial?.authors)
        assertEquals("", partial?.publisher)
        assertNull(partial?.coverUrl)
    }
}
