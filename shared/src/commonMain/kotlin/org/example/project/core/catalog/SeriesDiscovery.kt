package org.example.project.core.catalog

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.*

data class SeriesCatalogSuggestion(
    val title: String,
    val author: String,
    val source: String,
    val year: Int? = null,
    val isbn: String? = null,
    val language: String? = null,
    val explicitlyInSeries: Boolean = false,
)

/** Percent-encoding every non-unreserved UTF-8 byte avoids URL query injection. */
internal fun encodeCatalogQuery(input: String): String {
    val hex = "0123456789ABCDEF"
    return buildString {
        input.take(110).encodeToByteArray().forEach { b ->
            val n = b.toInt() and 255
            if ((n in 65..90) || (n in 97..122) || (n in 48..57) ||
                n == 45 || n == 95 || n == 46 || n == 126) append(n.toChar())
            else {
                append('%')
                append(hex[n shr 4])
                append(hex[n and 15])
            }
        }
    }
}

private fun JsonObject.stringField(name: String): String? =
    (this[name] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.arrayStrings(name: String): List<String> =
    (this[name] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }

private fun normalized(value: String) = value.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

private fun relevant(
    candidateTitle: String,
    explicitSeries: List<String>,
    series: String,
    author: String,
    expectedAuthors: List<String>,
): Boolean {
    val key = normalized(series)
    if (key.isBlank()) return false
    if (explicitSeries.any { normalized(it) == key ||
            normalized(it).startsWith("$key ") }) return true
    val titleKey = normalized(candidateTitle)
    if (!(titleKey.contains(key) && key.length >= 4)) return false
    // Title matches alone can be homonyms; where possible require the same author.
    if (expectedAuthors.isEmpty()) return true
    val given = normalized(author)
    return expectedAuthors.any { it.isNotBlank() && (
        given == normalized(it) || given.contains(normalized(it)) ||
            normalized(it).contains(given) && given.isNotBlank()
    ) }
}

fun parseOpenLibrarySeriesSuggestions(
    json: String,
    name: String,
    expectedAuthors: List<String>,
): List<SeriesCatalogSuggestion> {
    val root = Json.parseToJsonElement(json) as? JsonObject ?: return emptyList()
    return (root["docs"] as? JsonArray).orEmpty().mapNotNull { raw ->
        val doc = raw as? JsonObject ?: return@mapNotNull null
        val title = doc.stringField("title")?.trim()?.take(180).orEmpty()
        val authors = doc.arrayStrings("author_name")
        val listedSeries = doc.arrayStrings("series")
        if (title.isBlank() || !relevant(title, listedSeries, name,
                authors.joinToString("; "), expectedAuthors)) return@mapNotNull null
        val isbn = doc.arrayStrings("isbn")
            .firstOrNull { it.length in 10..13 && it.all { c -> c.isDigit() || c == 'X' } }
        SeriesCatalogSuggestion(
            title = title,
            author = authors.joinToString("; ").take(150),
            source = "Open Library",
            year = doc.stringField("first_publish_year")?.toIntOrNull(),
            isbn = isbn,
            explicitlyInSeries = listedSeries.any { normalized(it) == normalized(name) ||
                normalized(it).startsWith(normalized(name) + " ") },
        )
    }
}

fun parseGoogleSeriesSuggestions(
    json: String,
    name: String,
    expectedAuthors: List<String>,
): List<SeriesCatalogSuggestion> {
    val root = Json.parseToJsonElement(json) as? JsonObject ?: return emptyList()
    return (root["items"] as? JsonArray).orEmpty().mapNotNull { raw ->
        val doc = (raw as? JsonObject)?.get("volumeInfo") as? JsonObject
            ?: return@mapNotNull null
        val title = doc.stringField("title")?.trim()?.take(180).orEmpty()
        val authors = doc.arrayStrings("authors")
        if (title.isBlank() || !relevant(
                title, emptyList(), name, authors.joinToString("; "), expectedAuthors,
            )) return@mapNotNull null
        val identifiers = (doc["industryIdentifiers"] as? JsonArray).orEmpty()
            .mapNotNull {
                (it as? JsonObject)?.stringField("identifier")
            }
        SeriesCatalogSuggestion(
            title = title,
            author = authors.joinToString("; ").take(150),
            source = "Google Books",
            year = Regex("(?:19|20)\\d{2}")
                .find(doc.stringField("publishedDate").orEmpty())?.value?.toIntOrNull(),
            isbn = identifiers.firstOrNull { it.length in 10..13 },
            language = doc.stringField("language"),
            explicitlyInSeries = false,
        )
    }
}

/** User-triggered catalog hints only; never use search results to invent series length. */
suspend fun discoverRelatedSeriesBooks(
    seriesName: String,
    authors: List<String>,
    knownTitles: Set<String>,
): List<SeriesCatalogSuggestion> = coroutineScope {
    val name = seriesName.trim().take(110)
    require(name.length >= 3) { "Podaj pełną nazwę serii." }
    val query = encodeCatalogQuery(name)
    val open = async {
        runCatching {
            fetchCatalogJson(
                "https://openlibrary.org/search.json?q=$query&fields=title,author_name,series,isbn,first_publish_year,cover_i,key&limit=30"
            )?.decodeToString()?.let {
                parseOpenLibrarySeriesSuggestions(it, name, authors)
            }.orEmpty()
        }.getOrDefault(emptyList())
    }
    val google = async {
        runCatching {
            fetchCatalogJson(
                "https://www.googleapis.com/books/v1/volumes?q=$query&maxResults=20"
            )?.decodeToString()?.let {
                parseGoogleSeriesSuggestions(it, name, authors)
            }.orEmpty()
        }.getOrDefault(emptyList())
    }
    val owned = knownTitles.map(::normalized).toSet()
    (open.await() + google.await())
        .filterNot { normalized(it.title) in owned }
        .distinctBy { normalized(it.title) + "|" + normalized(it.author) }
        .sortedWith(compareByDescending<SeriesCatalogSuggestion> { it.explicitlyInSeries }
            .thenBy { it.title })
        .take(18)
}
