package org.example.project.feature.library

import kotlinx.serialization.json.*

/** Private local draft only; it is not part of LAN sync or the book database. */
internal data class MobileBookDraft(
    val title: String = "",
    val author: String = "",
    val isbn: String = "",
    val publisher: String = "",
    val year: String = "",
    val series: String = "",
    val seriesNumber: String = "",
    val genres: String = "",
    val tags: String = "",
    val description: String = "",
    val coverUrl: String? = null,
    val wishlist: Boolean = false,
    val binding: String = "UNKNOWN",
)

/** Persist locally so that an interrupted scan/form can be resumed later. */
internal expect suspend fun loadMobileBookDraft(): MobileBookDraft?
internal expect suspend fun storeMobileBookDraft(draft: MobileBookDraft?)


internal fun encodeMobileBookDraft(value: MobileBookDraft): String = buildJsonObject {
    put("title", value.title)
    put("author", value.author)
    put("isbn", value.isbn)
    put("publisher", value.publisher)
    put("year", value.year)
    put("series", value.series)
    put("seriesNumber", value.seriesNumber)
    put("genres", value.genres)
    put("tags", value.tags)
    put("description", value.description)
    value.coverUrl?.let { put("coverUrl", it) }
    put("wishlist", value.wishlist)
    put("binding", value.binding)
}.toString()

internal fun decodeMobileBookDraft(raw: String): MobileBookDraft? =
    runCatching {
        val obj = Json.parseToJsonElement(raw) as JsonObject
        fun str(key: String) = (obj[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
        MobileBookDraft(
            title = str("title"), author = str("author"), isbn = str("isbn"),
            publisher = str("publisher"), year = str("year"), series = str("series"),
            seriesNumber = str("seriesNumber"), genres = str("genres"), tags = str("tags"),
            description = str("description"), coverUrl = str("coverUrl").ifBlank { null },
            wishlist = str("wishlist") == "true",
            binding = str("binding").ifBlank { "UNKNOWN" },
        )
    }.getOrNull()
