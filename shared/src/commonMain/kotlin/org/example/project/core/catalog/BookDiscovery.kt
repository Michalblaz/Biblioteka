package org.example.project.core.catalog

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.*
import org.example.project.core.model.isValidIsbn

/** OCR is advisory: nothing is saved until the user approves a catalogue match. */
data class CoverTextLine(val text: String, val height: Int = 0, val top: Int = 0)
data class CoverReading(val title: String, val author: String, val lines: List<String>)

private val coverNoise = Regex(
    "(?i)^(bestseller|nr\\.?\\s*1|new york times|światowy bestseller|nowość|wydawnictwo|roman|powieść|tom \\d+|seria|film na podstawie|literacka nagroda|laureat).*"
)

/** Pick likely title from larger lettering; allow the reader to correct every guess. */
fun proposeCoverReading(raw: List<CoverTextLine>): CoverReading {
    val lines = raw
        .map { it.copy(text = it.text.replace(Regex("\\s+"), " ").trim().take(130)) }
        .filter { line -> line.text.count(Char::isLetter) >= 3 && !coverNoise.matches(line.text) }
        .distinctBy { it.text.lowercase() }
        .take(40)
    val sorted = lines.sortedWith(compareByDescending<CoverTextLine> { it.height }
        .thenBy { it.top })
    val title = sorted.firstOrNull { it.text.length >= 4 }?.text.orEmpty()
    // Avoid guessing the author when OCR is ambiguous.
    return CoverReading(title, "", lines.sortedBy { it.top }.map { it.text })
}

private fun JsonObject.string(name: String): String? =
    (this[name] as? JsonPrimitive)?.contentOrNull
private fun JsonObject.child(name: String): JsonObject? = this[name] as? JsonObject
private fun JsonObject.array(name: String): JsonArray =
    (this[name] as? JsonArray) ?: JsonArray(emptyList())
private fun JsonObject.words(name: String): List<String> =
    array(name).mapNotNull { (it as? JsonPrimitive)?.contentOrNull }

private fun yearOf(value: String?): Int? =
    Regex("(?:1[5-9]|20)\\d{2}").find(value.orEmpty())?.value?.toIntOrNull()

private fun validIdentifier(ids: List<String>): String =
    ids.map { it.uppercase().filter { ch -> ch.isDigit() || ch == 'X' } }
        .firstOrNull { it.isNotBlank() && isValidIsbn(it) }.orEmpty()

fun parseGoogleTitleResults(json: String): List<IsbnLookupResult> {
    val root = runCatching { Json.parseToJsonElement(json) as? JsonObject }.getOrNull()
        ?: return emptyList()
    return root.array("items").mapNotNull { raw ->
        val volume = (raw as? JsonObject)?.child("volumeInfo") ?: return@mapNotNull null
        val title = volume.string("title")?.trim()?.take(220).orEmpty()
        if (title.isBlank()) return@mapNotNull null
        val ids = volume.array("industryIdentifiers").mapNotNull { (it as? JsonObject)?.string("identifier") }
        val covers = volume.child("imageLinks")?.let { images ->
            listOf("extraLarge", "large", "medium", "small", "thumbnail", "smallThumbnail")
                .mapNotNull { images.string(it)?.let(::safeGoogleCoverUrl) }.distinct()
        }.orEmpty()
        IsbnLookupResult(
            title = title + (volume.string("subtitle")?.let { ": $it" } ?: ""),
            authors = volume.words("authors").joinToString("; "),
            publisher = volume.string("publisher").orEmpty(),
            publicationYear = yearOf(volume.string("publishedDate")),
            isbn = validIdentifier(ids),
            coverUrl = covers.firstOrNull(),
            source = "Google Books (wyszukiwanie)",
            language = volume.string("language"),
            description = volume.string("description").orEmpty()
                .replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim().take(2500),
            exactIsbn = false,
            coverChoices = covers,
        )
    }
}

/** Search results describe works, NOT a verified specific edition: never copy an arbitrary ISBN. */
fun parseOpenLibraryTitleResults(json: String): List<IsbnLookupResult> {
    val root = runCatching { Json.parseToJsonElement(json) as? JsonObject }.getOrNull()
        ?: return emptyList()
    return root.array("docs").mapNotNull { raw ->
        val work = raw as? JsonObject ?: return@mapNotNull null
        val title = work.string("title")?.trim()?.take(220).orEmpty()
        if (title.isBlank()) return@mapNotNull null
        val cover = work.string("cover_i")?.toIntOrNull()
            ?.takeIf { it > 0 }?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg?default=false" }
        IsbnLookupResult(
            title = title,
            authors = work.words("author_name").joinToString("; "),
            publisher = "", // The work spans editions and publishers.
            publicationYear = null, // First publication is NOT the edition year.
            isbn = "", // No validated ISBN at the work level.
            coverUrl = cover,
            source = "Open Library (utwór)",
            language = null,
            exactIsbn = false,
            coverChoices = listOfNotNull(cover),
        )
    }
}

internal fun discoveryNormalize(value: String): String =
    value.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .replace(Regex("\\s+"), " ").trim()

/** Reject unrelated catalogue hits; prefer Polish editions when titles really match. */
fun scoreBookMatch(found: IsbnLookupResult, wantedTitle: String, wantedAuthor: String): Int {
    val requested = discoveryNormalize(wantedTitle)
    val title = discoveryNormalize(found.title)
    if (requested.length < 3 || title.isEmpty()) return 0
    val a = requested.split(" ").filter { it.length > 2 }.toSet()
    val b = title.split(" ").filter { it.length > 2 }.toSet()
    val overlap = if (a.isEmpty()) 0.0 else a.intersect(b).size.toDouble() / a.size
    val titlePoints = when {
        requested == title -> 110
        title.startsWith("$requested ") || requested.startsWith("$title ") -> 90
        requested.length >= 5 && title.contains(requested) -> 85
        overlap >= 0.8 -> 75
        overlap >= 0.55 -> 55
        else -> 0
    }
    if (titlePoints == 0) return 0
    val author = discoveryNormalize(wantedAuthor)
    val candidates = discoveryNormalize(found.authors)
    val authorPoints = when {
        author.isBlank() -> 0
        candidates.isBlank() -> -3
        candidates.contains(author) || author.contains(candidates) -> 26
        author.split(" ").filter { it.length > 2 }
            .any { candidates.split(" ").contains(it) } -> 12
        else -> -25
    }
    // Exact title and author stay the strongest criteria; amongst close matches,
    // prefer the option that can fill more fields without manual typing.
    // A precise title outranks a looser title match even when that hit has
    // more filled-in fields. Completeness only decides between credible matches.
    return titlePoints * 2 + authorPoints +
        (if (found.language == "pl") 8 else 0) +
        editionMetadataScore(found)
}

fun rankBookMatches(
    results: List<IsbnLookupResult>, title: String, author: String,
): List<IsbnLookupResult> =
    results.filter { scoreBookMatch(it, title, author) >= 45 }
        .distinctBy {
            discoveryNormalize(it.title) + "|" + discoveryNormalize(it.authors) + "|" +
                it.isbn + "|" + it.publisher.lowercase()
        }
        .sortedByDescending { scoreBookMatch(it, title, author) }
        .take(24)

/**
 * Complement ISBN lookup and OCR with independent searches by title.
 * Exact edition cannot be inferred from the cover: user must confirm.
 */
suspend fun lookupBooksByTitle(title: String, author: String = ""): List<IsbnLookupResult> =
    coroutineScope {
        val titleText = title.trim().take(110)
        require(titleText.length >= 3) { "Wpisz przynajmniej trzy znaki tytułu." }
        val googleQuery = encodeCatalogQuery("intitle:" + titleText)
        val openQuery = encodeCatalogQuery(titleText)
        val bnQuery = encodeCatalogQuery(titleText)
        val google = async {
            runCatching {
                cachedCatalogJson(
                    "https://www.googleapis.com/books/v1/volumes?q=$googleQuery&maxResults=30"
                )?.decodeToString()?.let(::parseGoogleTitleResults).orEmpty()
            }.getOrDefault(emptyList())
        }
        val open = async {
            runCatching {
                cachedCatalogJson(
                    "https://openlibrary.org/search.json?q=$openQuery&fields=title,author_name,publisher,first_publish_year,cover_i,key&limit=30"
                )?.decodeToString()?.let(::parseOpenLibraryTitleResults).orEmpty()
            }.getOrDefault(emptyList())
        }
        val national = async {
            runCatching {
                cachedCatalogJson(
                    "https://data.bn.org.pl/api/institutions/bibs.json?title=$bnQuery&limit=20"
                )?.decodeToString()?.let(::parseNationalLibraryTitleRecords).orEmpty()
            }.getOrDefault(emptyList())
        }
        val sharedCatalog = async {
            runCatching {
                cachedCatalogJson(
                    "https://data.bn.org.pl/api/networks/bibs.json?title=$bnQuery&limit=20"
                )?.decodeToString()?.let {
                    parseNationalLibraryTitleRecords(it, "Połączone katalogi BN (tytuł)")
                }.orEmpty()
            }.getOrDefault(emptyList())
        }
        rankBookMatches(
            google.await() + national.await() + sharedCatalog.await() + open.await(),
            titleText, author,
        )
    }
