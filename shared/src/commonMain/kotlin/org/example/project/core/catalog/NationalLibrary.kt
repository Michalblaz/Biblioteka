package org.example.project.core.catalog

import kotlinx.serialization.json.*

private fun JsonObject.bnField(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull

/** The API exposes MARC21 fields; use only records with matching ISBN-10/13. */
fun parseNationalLibraryRecords(
    raw: String,
    requestedIsbn: String,
    sourceName: String = "Biblioteka Narodowa (MARC21)",
    titleMode: Boolean = false,
): List<IsbnLookupResult> {
    val root = Json.parseToJsonElement(raw) as? JsonObject ?: return emptyList()
    val list = root["bibs"] as? JsonArray ?: return emptyList()
    return list.mapNotNull { item ->
        val entry = item as? JsonObject ?: return@mapNotNull null
        val marc = entry["marc"] as? JsonObject ?: return@mapNotNull null
        val fields = marc["fields"] as? JsonArray ?: return@mapNotNull null
        fun get(tag: String, code: String): List<String> = fields.flatMap { field ->
            val match = (field as? JsonObject)?.get(tag) as? JsonObject
                ?: return@flatMap emptyList()
            val subs = match["subfields"] as? JsonArray ?: return@flatMap emptyList()
            subs.mapNotNull { sub -> (sub as? JsonObject)?.bnField(code)?.trim() }
        }
        val identifiers = get("020", "a").map {
            it.substringBefore("(").substringBefore(" ").replace("-", "")
                .filter { character -> character.isDigit() || character == 'X' }
        }.filter { it.length == 10 || it.length == 13 }
        if (!titleMode && identifiers.none { isEquivalentIsbn(it, requestedIsbn) }) return@mapNotNull null
        val title = (get("245", "a").firstOrNull().orEmpty() + " " +
            get("245", "b").firstOrNull().orEmpty()).trim()
            .trimEnd(' ', '/', ':', ';', '.')
        if (title.isEmpty()) return@mapNotNull null
        val person = get("100", "a").firstOrNull()
            ?: get("700", "a").firstOrNull().orEmpty()
        val publisher = (get("264", "b") + get("260", "b"))
            .firstOrNull().orEmpty().trim().trimEnd('.', ',', ':')
        val date = (get("264", "c") + get("260", "c")).firstOrNull()
        val year = date?.let { Regex("(?:1[5-9]|20)\\d{2}").find(it)?.value?.toIntOrNull() }
        val control008 = fields.mapNotNull { field ->
            ((field as? JsonObject)?.get("008") as? JsonPrimitive)?.contentOrNull
        }.firstOrNull()
        val language = when (control008?.drop(35)?.take(3)) {
            "pol" -> "pl"
            "eng" -> "en"
            else -> null
        }
        // 490 / 830 are explicit catalog series fields. Never infer a volume
        // from an unrelated title or a vague Google Books search hit.
        val seriesName = (get("490", "a") + get("830", "a"))
            .firstOrNull()?.trim()?.trimEnd('.', ',', ':', '/', ';', ' ')?.trim()?.take(180)
            ?.takeIf(String::isNotBlank)
        val seriesNumber = (get("490", "v") + get("830", "v"))
            .firstOrNull()?.trim()?.let { v ->
                Regex("(?i)(?:^|\\s)(?:t(?:om)?\\.?|vol\\.?|nr)\\s*(\\d{1,3})(?:\\b|$)")
                    .find(v)?.groupValues?.get(1)?.toIntOrNull()
                    ?: Regex("^\\d{1,3}$").matchEntire(v)?.value?.toIntOrNull()
            }?.takeIf { it in 1..999 }
        IsbnLookupResult(
            title = title,
            authors = person.trimEnd(',', '.', ' '),
            publisher = publisher,
            publicationYear = year,
            isbn = if (titleMode) identifiers.firstOrNull().orEmpty() else requestedIsbn,
            coverUrl = null,
            source = sourceName,
            language = language,
            exactIsbn = !titleMode,
            seriesName = seriesName,
            seriesOrder = seriesNumber,
        )
    }.distinctBy { listOf(it.title, it.publisher, it.publicationYear) }.take(15)
}

/** Search by title returns possible works/editions, not a verified ISBN match. */
fun parseNationalLibraryTitleRecords(
    json: String, sourceName: String = "Biblioteka Narodowa (tytuł)",
): List<IsbnLookupResult> =
    parseNationalLibraryRecords(
        json, requestedIsbn = "", sourceName = sourceName, titleMode = true,
    )

/** Checksums are generated only for normalization, not retroactive DB validation. */
fun isEquivalentIsbn(first: String, second: String): Boolean {
    val a = first.filter { it.isDigit() || it == 'X' }
    val b = second.filter { it.isDigit() || it == 'X' }
    if (a == b) return true
    fun to13(isbn10: String): String? {
        if (isbn10.length != 10) return null
        val first9 = isbn10.take(9)
        if (!first9.all(Char::isDigit)) return null
        val base = "978" + first9
        val checksum = (10 - base.mapIndexed { i, ch ->
            (ch - '0') * if (i % 2 == 0) 1 else 3
        }.sum() % 10) % 10
        return base + checksum.toString()
    }
    return (a.length == 10 && to13(a) == b) ||
        (b.length == 10 && to13(b) == a)
}
