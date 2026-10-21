package org.example.project.core.catalog

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.example.project.core.media.readLibraryImage
import org.example.project.core.model.isValidIsbn

data class IsbnLookupResult(
    val title: String,
    val authors: String,
    val publisher: String,
    val publicationYear: Int?,
    val isbn: String,
    val coverUrl: String?,
    val source: String = "Open Library",
)

private fun JsonObject.text(key: String): String? = this[key]?.let {
    runCatching { it.jsonPrimitive.content }.getOrNull()
}

private fun JsonObject.firstText(key: String): String? =
    (this[key] as? JsonArray)?.firstOrNull()?.let {
        runCatching { it.jsonPrimitive.content }.getOrNull()
    }

fun parseOpenLibraryResponse(json: String, isbn: String): IsbnLookupResult? {
    val root = Json.parseToJsonElement(json) as? JsonObject ?: return null
    val doc = (root["docs"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
    val title = doc.text("title")?.trim().orEmpty()
    if (title.isBlank()) return null
    val cover = doc.text("cover_i")?.toLongOrNull()
    return IsbnLookupResult(
        title = title,
        authors = (doc["author_name"] as? JsonArray)
            ?.mapNotNull { runCatching { it.jsonPrimitive.content }.getOrNull() }
            ?.joinToString("; ").orEmpty(),
        publisher = doc.firstText("publisher").orEmpty(),
        publicationYear = doc.text("first_publish_year")?.toIntOrNull(),
        isbn = isbn,
        coverUrl = cover?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg?default=false" },
    )
}

/**
 * Open Library Search API; result is a *suggestion* and may describe another
 * edition of the same work. Never overwrite the form without user review.
 */
suspend fun lookupIsbn(isbnInput: String): IsbnLookupResult? {
    val isbn = isbnInput.uppercase().filterNot { it == '-' || it.isWhitespace() }
    require(isValidIsbn(isbn) && isbn.isNotBlank()) { "Wpisz poprawny format ISBN-10/13" }
    val url = "https://openlibrary.org/search.json?isbn=$isbn" +
        "&fields=title,author_name,publisher,first_publish_year,cover_i&limit=1"
    val bytes = fetchOpenLibraryJson(url) ?: return null
    return parseOpenLibraryResponse(bytes.decodeToString(), isbn)
}

expect suspend fun fetchOpenLibraryJson(url: String): ByteArray?
