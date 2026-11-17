package org.example.project.core.catalog

import kotlinx.serialization.json.*
import org.example.project.core.model.isValidIsbn
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class IsbnLookupResult(
    val title: String,
    val authors: String,
    val publisher: String,
    val publicationYear: Int?,
    val isbn: String,
    val coverUrl: String?,
    val source: String = "Open Library",
    val language: String? = null,
    val description: String = "",
    val exactIsbn: Boolean = true,
    val seriesName: String? = null,
    val seriesOrder: Int? = null,
    val coverChoices: List<String> = emptyList(),
)

data class IsbnLookupOptions(
    val editions: List<IsbnLookupResult>,
    val covers: List<String>,
)

private fun JsonObject.str(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull
private fun JsonObject.obj(key: String) = this[key] as? JsonObject
private fun JsonObject.arr(key: String) = this[key] as? JsonArray ?: JsonArray(emptyList())
private fun JsonObject.strings(key: String) = arr(key).mapNotNull {
    (it as? JsonPrimitive)?.contentOrNull
}
private fun JsonObject.year(key: String): Int? =
    str(key)?.let { date ->
        Regex("(?:1[4-9]|20)\\d{2}").find(date)?.value?.toIntOrNull()
    }?.takeIf { it in 1450..2100 }
private fun cover(id: Int?) =
    id?.takeIf { it > 0 }?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg?default=false" }
private fun JsonObject.coverIds(): List<String> =
    arr("covers").mapNotNull { (it as? JsonPrimitive)?.intOrNull?.let(::cover) }
private fun olLanguage(code: String?): String? = when {
    code == null -> null
    code.endsWith("/pol") -> "pl"
    code.endsWith("/eng") -> "en"
    else -> code.substringAfterLast('/').take(3)
}
private fun htmlPlain(source: String): String =
    source.replace(Regex("<[^>]*>"), " ").replace("&amp;", "&")
        .replace("&quot;", "\"").replace("&#39;", "'")
        .replace(Regex("\\s+"), " ").trim().take(2500)

/** Legacy parser remains available for older importer tests and search fallback. */
fun parseOpenLibraryResponse(json: String, isbn: String): IsbnLookupResult? {
    val root = Json.parseToJsonElement(json) as? JsonObject ?: return null
    val doc = root.arr("docs").firstOrNull() as? JsonObject ?: return null
    val title = doc.str("title")?.trim().orEmpty()
    if (title.isBlank()) return null
    val img = cover(doc.str("cover_i")?.toIntOrNull())
    return IsbnLookupResult(
        title = title,
        authors = doc.strings("author_name").joinToString("; "),
        publisher = doc.strings("publisher").firstOrNull().orEmpty(),
        publicationYear = doc.year("first_publish_year"),
        isbn = isbn,
        coverUrl = img,
        source = "Open Library (wynik ogólny)",
        exactIsbn = false,
        coverChoices = listOfNotNull(img),
    )
}

fun parseOpenLibraryEdition(
    json: String, requestedIsbn: String, authorNames: List<String> = emptyList(),
): IsbnLookupResult? {
    val root = Json.parseToJsonElement(json) as? JsonObject ?: return null
    val title = root.str("title")?.trim().orEmpty()
    if (title.isBlank()) return null
    val identifiers = root.strings("isbn_13") + root.strings("isbn_10")
    val exact = identifiers.any { isEquivalentIsbn(it, requestedIsbn) }
    val covers = root.coverIds().distinct()
    val description = when (val el = root["description"]) {
        is JsonPrimitive -> el.contentOrNull.orEmpty()
        is JsonObject -> el.str("value").orEmpty()
        else -> ""
    }
    return IsbnLookupResult(
        title = title,
        authors = authorNames.joinToString("; "),
        publisher = root.strings("publishers").firstOrNull().orEmpty(),
        publicationYear = root.year("publish_date"),
        isbn = identifiers.firstOrNull { it.filter(Char::isLetterOrDigit).uppercase() == requestedIsbn }
            ?: identifiers.firstOrNull() ?: requestedIsbn,
        coverUrl = covers.firstOrNull(),
        language = (root.arr("languages").firstOrNull() as? JsonObject)?.str("key")?.let(::olLanguage),
        description = htmlPlain(description),
        exactIsbn = exact,
        coverChoices = covers,
        seriesName = root.strings("series").firstOrNull()?.trim()?.takeIf(String::isNotBlank),
    )
}

fun parseGoogleBooksOptions(json: String, requestedIsbn: String): List<IsbnLookupResult> {
    val root = Json.parseToJsonElement(json) as? JsonObject ?: return emptyList()
    return root.arr("items").mapNotNull { entry ->
        val vol = (entry as? JsonObject)?.obj("volumeInfo") ?: return@mapNotNull null
        val title = vol.str("title")?.trim().orEmpty()
        if (title.isEmpty()) return@mapNotNull null
        val ids = vol.arr("industryIdentifiers").mapNotNull { i ->
            (i as? JsonObject)?.str("identifier")?.filter(Char::isLetterOrDigit)?.uppercase()
        }
        val exact = ids.any { isEquivalentIsbn(it, requestedIsbn) }
        // Never copy English or unrelated metadata under a Polish scanned ISBN.
        if (!exact) return@mapNotNull null
        val covers = vol.obj("imageLinks")?.let { link ->
            listOf("extraLarge", "large", "medium", "small", "thumbnail", "smallThumbnail")
                .mapNotNull { link.str(it) }
                .mapNotNull(::safeGoogleCoverUrl).distinct()
        }.orEmpty()
        IsbnLookupResult(
            title = title + (vol.str("subtitle")?.let { ": $it" } ?: ""),
            authors = vol.strings("authors").joinToString("; "),
            publisher = vol.str("publisher").orEmpty(),
            publicationYear = vol.year("publishedDate"),
            isbn = requestedIsbn,
            coverUrl = covers.firstOrNull(),
            source = "Google Books",
            language = vol.str("language"),
            description = htmlPlain(vol.str("description").orEmpty()),
            exactIsbn = true,
            coverChoices = covers,
        )
    }
}

fun safeGoogleCoverUrl(raw: String): String? {
    val https = if (raw.startsWith("http://")) "https://" + raw.removePrefix("http://") else raw
    return https.takeIf {
        (it.startsWith("https://books.google.com/books/content?") ||
         it.startsWith("https://books.googleusercontent.com/") ||
         it.startsWith("https://books.google.pl/books/content?")) &&
            it.length <= 1700
    }
}

fun parseOpenLibraryWorkEditions(json: String, requestedIsbn: String): List<IsbnLookupResult> {
    val root = Json.parseToJsonElement(json) as? JsonObject ?: return emptyList()
    return root.arr("entries").mapNotNull { entry ->
        val e = (entry as? JsonObject) ?: return@mapNotNull null
        val ids = e.strings("isbn_13") + e.strings("isbn_10")
        val exact = ids.any { isEquivalentIsbn(it, requestedIsbn) }
        val lang = (e.arr("languages").firstOrNull() as? JsonObject)?.str("key")?.let(::olLanguage)
        if (!exact && lang != "pl") return@mapNotNull null
        val edition = parseOpenLibraryEdition(e.toString(), requestedIsbn) ?: return@mapNotNull null
        edition.copy(
            isbn = ids.firstOrNull { it.filter(Char::isLetterOrDigit).uppercase() == requestedIsbn }
                ?: ids.firstOrNull().orEmpty(),
            exactIsbn = exact,
            language = lang,
            source = "Open Library (inne wydanie)",
        ).takeIf { it.isbn.isNotBlank() && isValidIsbn(it.isbn) }
    }
}

/**
 * Compare metadata usefulness *within* an ISBN confidence group.
 * A full but unrelated edition must NEVER outrank the confirmed scanned ISBN.
 * Values only count when present, and Polish text is preferred in a close match.
 */
fun editionMetadataScore(result: IsbnLookupResult): Int =
    (if (result.authors.isNotBlank()) 4 else 0) +
    (if (result.description.isNotBlank()) 4 else 0) +
    (if (result.publisher.isNotBlank()) 3 else 0) +
    (if (result.publicationYear != null) 3 else 0) +
    (if (result.coverUrl != null || result.coverChoices.isNotEmpty()) 3 else 0) +
    (if (result.language == "pl") 2 else 0) +
    (if (!result.seriesName.isNullOrBlank()) 1 else 0) +
    (if (result.seriesOrder != null) 1 else 0)

/** Exact scanned ISBN first; most complete metadata for that edition next. */
fun rankIsbnEditions(
    editions: List<IsbnLookupResult>, requestedIsbn: String,
): List<IsbnLookupResult> = editions
    .distinctBy {
        listOf(it.isbn.filter(Char::isLetterOrDigit).uppercase(), it.source, it.title, it.publisher)
    }
    .sortedWith(
        compareByDescending<IsbnLookupResult> {
            it.exactIsbn && isEquivalentIsbn(it.isbn, requestedIsbn)
        }
            .thenByDescending(::editionMetadataScore)
            .thenByDescending { it.language == "pl" }
            .thenByDescending { it.coverUrl != null }
    )

/** Add missing description, authors and cover from other catalogs of the same exact ISBN. */
fun enrichExactIsbnMatches(
    results: List<IsbnLookupResult>, requestedIsbn: String,
): List<IsbnLookupResult> {
    val exact = results.filter {
        it.exactIsbn && it.isbn.isNotBlank() && isEquivalentIsbn(it.isbn, requestedIsbn)
    }
    if (exact.size < 2) return results
    val mostUseful = exact.sortedWith(
        compareByDescending<IsbnLookupResult> { it.language == "pl" }
            .thenByDescending { it.description.isNotBlank() }
            .thenByDescending { it.coverUrl != null }
    )
    fun firstText(select: (IsbnLookupResult) -> String): String =
        mostUseful.map(select).firstOrNull(String::isNotBlank).orEmpty()
    val covers = exact.flatMap { it.coverChoices + listOfNotNull(it.coverUrl) }.distinct()
    return results.map { item ->
        if (!item.exactIsbn || !isEquivalentIsbn(item.isbn, requestedIsbn)) item
        else item.copy(
            authors = item.authors.ifBlank { firstText { it.authors } },
            publisher = item.publisher.ifBlank { firstText { it.publisher } },
            description = item.description.ifBlank { firstText { it.description } },
            publicationYear = item.publicationYear ?: mostUseful.firstNotNullOfOrNull { it.publicationYear },
            coverUrl = item.coverUrl ?: covers.firstOrNull(),
            coverChoices = covers.take(12),
            language = item.language ?: mostUseful.firstNotNullOfOrNull { it.language },
            seriesName = item.seriesName ?: mostUseful.firstNotNullOfOrNull { it.seriesName },
            seriesOrder = item.seriesOrder ?: mostUseful.firstNotNullOfOrNull { it.seriesOrder },
        )
    }
}

/** Convert 978-prefixed ISBN-13 to ISBN-10 for catalogs indexed by the older number. */
fun isbn13To10(isbn: String): String? {
    val value = isbn.filter(Char::isDigit)
    if (value.length != 13 || !value.startsWith("978")) return null
    val base = value.substring(3, 12)
    val sum = base.mapIndexed { index, ch -> (ch - '0') * (10 - index) }.sum()
    val remainder = (11 - sum % 11) % 11
    return base + if (remainder == 10) "X" else remainder.toString()
}

/** Prefer ISBN-specific editions; never silently choose a different-language work. */
suspend fun lookupIsbnOptions(input: String): IsbnLookupOptions {
    val isbn = input.uppercase().filterNot { it == '-' || it.isWhitespace() }
    require(isbn.isNotBlank() && isValidIsbn(isbn)) { "Podaj ISBN-10 lub ISBN-13" }
    // Exact-edition catalogs are independent and often complement each other.
    // Parallel bounded queries avoid serial network delays on weak mobile Wi-Fi.
    val candidates = mutableListOf<IsbnLookupResult>()
    var exactJson: String? = null
    coroutineScope {
        val national = async {
            runCatching {
                cachedCatalogJson("https://data.bn.org.pl/api/institutions/bibs.json?isbnIssn=$isbn&limit=20")
                    ?.decodeToString()
                    ?.let { parseNationalLibraryRecords(it, isbn) }
            }.getOrNull().orEmpty()
        }
        val sharedCatalog = async {
            runCatching {
                cachedCatalogJson("https://data.bn.org.pl/api/networks/bibs.json?isbnIssn=$isbn&limit=20")
                    ?.decodeToString()?.let {
                        parseNationalLibraryRecords(it, isbn, "Połączone katalogi BN")
                    }
            }.getOrNull().orEmpty()
        }
        val openLibrary = async {
            runCatching {
                cachedCatalogJson("https://openlibrary.org/isbn/$isbn.json")?.decodeToString()
                    ?: isbn13To10(isbn)?.let { isbn10 ->
                        cachedCatalogJson("https://openlibrary.org/isbn/$isbn10.json")?.decodeToString()
                    }
            }.getOrNull()
        }
        val google = async {
            runCatching {
                cachedCatalogJson("https://www.googleapis.com/books/v1/volumes?q=isbn:$isbn&maxResults=30")
                    ?.decodeToString()?.let { parseGoogleBooksOptions(it, isbn) }
            }.getOrNull().orEmpty()
        }
        candidates.addAll(national.await())
        candidates.addAll(sharedCatalog.await())
        exactJson = openLibrary.await()
        exactJson?.let { raw ->
            runCatching { parseOpenLibraryEdition(raw, isbn) }.getOrNull()
                ?.let(candidates::add)
        }
        candidates.addAll(google.await())
    }

    val search = runCatching { cachedCatalogJson(
        "https://openlibrary.org/search.json?isbn=$isbn&fields=title,author_name,publisher,first_publish_year,cover_i,key&limit=5"
    ) }.getOrNull()?.let { runCatching { parseOpenLibraryResponse(it.decodeToString(), isbn) }.getOrNull() }
    if (candidates.isEmpty() && search != null) {
        candidates += search
        // OCR/title search may find a related work that exact-ISBN indexes miss.
        // Such candidates are explicitly non-exact and need user confirmation.
        candidates += runCatching {
            lookupBooksByTitle(search.title, search.authors).map {
                it.copy(exactIsbn = false)
            }
        }.getOrDefault(emptyList())
    }

    // Discover related Polish editions but never silently select them.
    val workKey = exactJson?.let { raw ->
        runCatching {
            (Json.parseToJsonElement(raw) as? JsonObject)?.arr("works")
                ?.firstOrNull()?.let { item -> (item as? JsonObject)?.str("key") }
        }.getOrNull()
    }?.takeIf { Regex("/works/OL[0-9]+W").matches(it) }
    if (workKey != null) {
        runCatching { cachedCatalogJson("https://openlibrary.org$workKey/editions.json?limit=70") }
            .getOrNull()?.let { runCatching { parseOpenLibraryWorkEditions(it.decodeToString(), isbn) }
                .getOrDefault(emptyList()) }
            ?.let(candidates::addAll)
    }
    val ranked = rankIsbnEditions(enrichExactIsbnMatches(candidates, isbn), isbn).take(18)
    val covers = ranked.flatMap { it.coverChoices + listOfNotNull(it.coverUrl) }
        .distinct().take(25)
    return IsbnLookupOptions(ranked, covers)
}

/** Old call kept for callers expecting one best match. */
suspend fun lookupIsbn(isbnInput: String): IsbnLookupResult? =
    lookupIsbnOptions(isbnInput).editions.firstOrNull()

expect suspend fun fetchCatalogJson(url: String): ByteArray?
