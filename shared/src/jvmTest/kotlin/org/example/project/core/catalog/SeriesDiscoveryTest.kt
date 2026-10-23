package org.example.project.core.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SeriesDiscoveryTest {
    @Test
    fun urlEncodesPolishCharactersAndQueryPunctuation() {
        val value = encodeCatalogQuery("Żółty Motyl & książka")
        assertTrue(value.contains("%C5%BB"))
        assertTrue(value.contains("%26"))
        assertTrue(value.contains("%20"))
        assertTrue(!value.contains("&"))
    }

    @Test
    fun doesNotAssumeUnrelatedResultsAreSeriesMembers() {
        val json = """{"docs":[
          {"title":"Niepowiązany tom","author_name":["Autor X"]},
          {"title":"Bajeczna Akademia Cienia 2","author_name":["Autor A"]},
          {"title":"Kolejna część","series":["Akademia Cienia"],"author_name":["Autor A"]}
        ]}"""
        val choices = parseOpenLibrarySeriesSuggestions(json,"Akademia Cienia",listOf("Autor A"))
        assertEquals(2, choices.size)
        assertTrue(choices.any { it.title == "Kolejna część" && it.explicitlyInSeries })
    }
    @Test
    fun googleTitleMatchNeverProvesSeries() {
        val json = """{"items":[{"volumeInfo":{
          "title":"Akademia Cienia: Tom kolejny",
          "authors":["Autor A"],"language":"pl",
          "industryIdentifiers":[{"identifier":"9780306406157"}]
        }}]}"""
        val item = parseGoogleSeriesSuggestions(json,"Akademia Cienia",listOf("Autor A")).single()
        assertEquals("9780306406157",item.isbn)
        assertTrue(!item.explicitlyInSeries)
    }
}
