package org.example.project.core.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertNull

class IsbnDiscoveryTest {
    @Test
    fun exactOpenLibraryEditionUsesItsOwnPublisherYearAndCovers() {
        val json = """{
          "title":"Polski tytuł",
          "isbn_13":["9788324076543"],
          "publishers":["Polskie Wydawnictwo"],
          "publish_date":"2022",
          "languages":[{"key":"/languages/pol"}],
          "covers":[111,222]
        }"""
        val item = parseOpenLibraryEdition(json,"9788324076543")!!
        assertEquals("Polski tytuł", item.title)
        assertEquals("Polskie Wydawnictwo", item.publisher)
        assertEquals(2022,item.publicationYear)
        assertEquals("pl",item.language)
        assertTrue(item.exactIsbn)
        assertEquals(2,item.coverChoices.size)
    }
    @Test
    fun googleRejectsWrongIsbnAndRetainsPolishMatchingEdition() {
        val json = """{"items":[
          {"volumeInfo":{"title":"Wrong English","language":"en",
             "industryIdentifiers":[{"type":"ISBN_13","identifier":"9781234567890"}]}},
          {"volumeInfo":{"title":"Polskie wydanie","authors":["Autorka"],
             "publisher":"Wydawca PL", "publishedDate":"2020-08",
             "language":"pl",
             "industryIdentifiers":[{"type":"ISBN_13","identifier":"9788324076543"}],
             "imageLinks":{"thumbnail":"http://books.google.com/books/content?id=TEST&printsec=frontcover"},
             "description":"<p>Opis książki</p>"}}]}"""
        val items=parseGoogleBooksOptions(json,"9788324076543")
        assertEquals(1,items.size)
        assertEquals("Polskie wydanie",items[0].title)
        assertEquals("Autorka",items[0].authors)
        assertEquals(2020,items[0].publicationYear)
        assertTrue(items[0].coverUrl!!.startsWith("https://books.google.com/"))
        assertEquals("Opis książki",items[0].description)
    }
    @Test
    fun relatedEditionsPreferExactAndPolishButRequireSelection() {
        val fixture="""{"entries":[
          {"title":"English","isbn_13":["9781234567890"],"languages":[{"key":"/languages/eng"}]},
          {"title":"Polskie inne wydanie","isbn_13":["9788300012345"],
           "languages":[{"key":"/languages/pol"}],"covers":[555]},
          {"title":"Skanowane","isbn_13":["9788324076543"],
           "languages":[{"key":"/languages/pol"}],"covers":[111]}
        ]}"""
        val options=parseOpenLibraryWorkEditions(fixture,"9788324076543")
        assertEquals(2, options.size)
        val ranked=rankIsbnEditions(options,"9788324076543")
        assertEquals("Skanowane",ranked[0].title)
        assertFalse(ranked[1].exactIsbn)
        assertNull(safeGoogleCoverUrl("https://example.com/cover.jpg"))
    }
}
