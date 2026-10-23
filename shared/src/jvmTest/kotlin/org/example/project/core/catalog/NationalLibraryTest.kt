package org.example.project.core.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class NationalLibraryTest {
    @Test
    fun parsesMatchingMARCRecordWithoutMislabelingEnglishEdition() {
        val fixture = """{"bibs":[
          {"marc":{"fields":[
            {"020":{"subfields":[{"a":"9780306406157"}]}},
            {"100":{"subfields":[{"a":"Polski Autor,"}]}},
            {"245":{"subfields":[{"a":"Przykładowa książka :"},{"b":"podtytuł /"}]}},
            {"264":{"subfields":[{"b":"Wydawnictwo Warszawa,"},{"c":"© 2023."}]}},
            {"008":"170313s2023    pl           |000 f pol  "}
          ]}},
          {"marc":{"fields":[
            {"020":{"subfields":[{"a":"9781234567890"}]}},
            {"245":{"subfields":[{"a":"Obce wydanie"}]}}
          ]}}
        ]}"""
        val parsed = parseNationalLibraryRecords(fixture, "9780306406157")
        assertEquals(1, parsed.size)
        assertEquals("Przykładowa książka : podtytuł", parsed[0].title)
        assertEquals("Polski Autor", parsed[0].authors)
        assertEquals("Wydawnictwo Warszawa", parsed[0].publisher)
        assertEquals(2023, parsed[0].publicationYear)
        assertEquals("9780306406157", parsed[0].isbn)
        assertTrue(parsed[0].exactIsbn)
    }
    @Test
    fun explicitMarcSeriesFieldsProvideNameAndVolumeNumber() {
        val fixture = """{"bibs":[{"marc":{"fields":[
          {"020":{"subfields":[{"a":"9780306406157"}]}},
          {"245":{"subfields":[{"a":"Księga drugiego tomu"}]}},
          {"490":{"subfields":[{"a":"Akademia Cienia ;"},{"v":"t. 2"}]}},
          {"008":"170313s2023    pl           |000 f pol  "}
        ]}}]}"""
        val found = parseNationalLibraryRecords(
            fixture, "9780306406157", "Połączone katalogi BN"
        ).single()
        assertEquals("Akademia Cienia", found.seriesName)
        assertEquals(2, found.seriesOrder)
        assertEquals("Połączone katalogi BN", found.source)
    }

    @Test
    fun isbn10MatchesEquivalentIsbn13ButNotDifferentEdition() {
        assertTrue(isEquivalentIsbn("0306406152", "9780306406157"))
        assertTrue(isEquivalentIsbn("9780306406157", "0306406152"))
        assertFalse(isEquivalentIsbn("9780306406157", "9780306406158"))
    }
}
