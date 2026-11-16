package org.example.project.core.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BookDiscoveryTest {
    @Test
    fun coverTextPrefersLargeTitleOverMarketing() {
        val text = proposeCoverReading(listOf(
            CoverTextLine("BESTSELLER", 90, 10),
            CoverTextLine("Zaginiony ogród", 78, 60),
            CoverTextLine("Anna Kowalska", 26, 240),
        ))
        assertEquals("Zaginiony ogród", text.title)
        assertTrue("Anna Kowalska" in text.lines)
        assertEquals("", text.author)
    }

    @Test
    fun googleTitleSearchProvidesMetadataWithoutClaimingExactIsbn() {
        val json = """{"items":[{"volumeInfo":{
            "title":"Dolina Cieni", "authors":["Ewa Przykładowa"],
            "publisher":"Polskie Wydawnictwo", "publishedDate":"2023",
            "language":"pl",
            "industryIdentifiers":[{"type":"ISBN_13","identifier":"9788324076543"}],
            "imageLinks":{"thumbnail":"http://books.google.com/books/content?id=123"}
        }}]}"""
        val results = parseGoogleTitleResults(json)
        assertEquals(1, results.size)
        assertEquals("Dolina Cieni", results[0].title)
        assertFalse(results[0].exactIsbn)
        assertEquals("9788324076543", results[0].isbn)
        assertTrue(results[0].coverUrl!!.startsWith("https://"))
    }

    @Test
    fun openLibraryWorkDoesNotInventAnEditionIsbn() {
        val json = """{"docs":[{
            "title":"Dolina Cieni",
            "author_name":["Ewa Przykładowa"],
            "isbn":["9780000000002","9780000000019"],
            "first_publish_year":2019, "cover_i":2357
        }]}"""
        val results = parseOpenLibraryTitleResults(json)
        assertEquals("", results.single().isbn)
        assertFalse(results.single().exactIsbn)
        assertEquals("Ewa Przykładowa", results.single().authors)
        assertEquals(null, results.single().publicationYear) // Work != edition
        assertEquals("", results.single().publisher)
    }

    @Test
    fun rankingFiltersUnrelatedResultsAndPrefersMatchingPolishBooks() {
        val results = listOf(
            IsbnLookupResult("Programming manual", "", "", null, "", null, language="en"),
            IsbnLookupResult("Dolina Cieni", "Ewa Przykładowa", "", null, "", null, language="pl"),
            IsbnLookupResult("Dolina Cieni", "Other Author", "", null, "", null, language="en"),
        )
        val ranked = rankBookMatches(results, "Dolina Cieni", "Ewa Przykładowa")
        assertEquals(2, ranked.size)
        assertEquals("Ewa Przykładowa", ranked[0].authors)
    }

    @Test
    fun isbnConversionAndEnrichmentRetainExactEdition() {
        assertEquals("0306406152", isbn13To10("9780306406157"))
        val isbn = "9780306406157"
        val a = IsbnLookupResult("Książka", "", "Wydawnictwo", 2022,
            isbn, null, "Biblioteka Narodowa", "pl", exactIsbn = true)
        val b = IsbnLookupResult("Książka", "Autor", "", null,
            isbn, "https://covers.openlibrary.org/b/id/10-L.jpg",
            "Open Library", "pl", "Opis", exactIsbn = true)
        val merged = enrichExactIsbnMatches(listOf(a, b), isbn).first()
        assertEquals("Autor", merged.authors)
        assertEquals("Wydawnictwo", merged.publisher)
        assertEquals("Opis", merged.description)
        assertTrue(merged.exactIsbn)
        assertTrue(merged.coverUrl != null)
    }
}
