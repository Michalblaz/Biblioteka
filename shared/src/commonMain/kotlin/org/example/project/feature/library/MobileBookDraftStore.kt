package org.example.project.feature.library

import kotlinx.serialization.Serializable

/** Private local draft only; it is not part of LAN sync or the book database. */
@Serializable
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
