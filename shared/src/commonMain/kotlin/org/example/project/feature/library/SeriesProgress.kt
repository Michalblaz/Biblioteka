package org.example.project.feature.library

import org.example.project.core.model.LibraryBook

/** A catalog gap is only a gap in the user's collection, not proof that a book was published. */
data class SeriesProgress(
    val name: String,
    val ownedVolumes: List<Int>,
    val missingVolumes: List<Int>,
    val withoutNumber: Int,
    val expectedTotal: Int?,
    val highestKnownVolume: Int?,
    val totalVerified: Boolean,
    val wishlistedVolumes: List<Int>,
) {
    val ownedCount: Int get() = ownedVolumes.size
    val possibleMissingCount: Int get() = missingVolumes.size
}

fun seriesKey(name: String): String = name.trim().lowercase().take(100)

fun calculateSeriesProgress(
    books: List<LibraryBook>,
    totals: Map<String, Int> = emptyMap(),
): List<SeriesProgress> = books
    .mapNotNull { it.seriesName?.trim()?.takeIf(String::isNotBlank) }
    .distinctBy(::seriesKey)
    .sortedBy(::seriesKey)
    .map { name ->
        val entries = books.filter { seriesKey(it.seriesName.orEmpty()) == seriesKey(name) }
        val owned = entries.filter { it.ownedCopyCount > 0 }
        val ownedNumbers = owned.mapNotNull { it.seriesOrder?.takeIf { n -> n in 1..999 } }
            .distinct().sorted()
        val known = entries.mapNotNull { it.seriesOrder?.takeIf { n -> n in 1..999 } }
        val expected = totals[seriesKey(name)]?.takeIf { it in 1..999 }
        val highest = known.maxOrNull()
        // A user-specified total is explicit; otherwise only show gaps up to the
        // highest locally numbered volume and never claim the series is finished.
        val upper = maxOf(expected ?: 0, highest ?: 0)
        val missing = if (upper == 0) emptyList() else (1..upper)
            .filterNot { it in ownedNumbers }
        SeriesProgress(
            name = name,
            ownedVolumes = ownedNumbers,
            missingVolumes = missing,
            withoutNumber = owned.count { it.seriesOrder == null || it.seriesOrder !in 1..999 },
            expectedTotal = expected,
            highestKnownVolume = highest,
            totalVerified = expected != null && (highest == null || expected >= highest),
            wishlistedVolumes = entries.filter { it.ownedCopyCount == 0 && it.tracking.isWishlisted }
                .mapNotNull { it.seriesOrder?.takeIf { n -> n in 1..999 } }
                .distinct().sorted(),
        )
    }
