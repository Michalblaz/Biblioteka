package org.example.project.feature.library

import org.example.project.core.catalog.IsbnLookupResult
import org.example.project.core.catalog.lookupBooksByTitle
import org.example.project.core.catalog.lookupIsbnOptions
import org.example.project.core.catalog.scoreBookMatch
import org.example.project.core.catalog.isEquivalentIsbn
import org.example.project.core.model.BookFormData
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.isValidIsbn
import kotlinx.coroutines.CancellationException

/**
 * Advisory search. ISBN confirmation is necessary before transferring
 * edition-specific fields; title matches may only propose text/cover for review.
 */
internal suspend fun findMetadataSuggestion(book: LibraryBook): IsbnLookupResult? {
    val isbn = book.primaryEdition?.isbn13.orEmpty()
    val exact = if (isbn.isNotBlank() && isValidIsbn(isbn)) {
        try {
            lookupIsbnOptions(isbn).editions.firstOrNull { it.exactIsbn }
        } catch (e: CancellationException) {
            throw e // the Stop button must cancel ongoing catalog requests
        } catch (_: Exception) {
            null
        }
    } else null
    if (exact != null) return exact
    if (book.title.trim().length < 3) return null
    return try {
        lookupBooksByTitle(book.title, book.authors.joinToString("; "))
            .firstOrNull { scoreBookMatch(it, book.title, book.authors.joinToString("; ")) >= 120 }
            ?.copy(exactIsbn = false)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/**
 * Fill blanks only. Do not alter user-edited fields, labels, collections, loans,
 * reading status, existing ISBN or the edition's binding.
 */
internal fun enrichedBookForm(book: LibraryBook, hit: IsbnLookupResult): BookFormData {
    val edition = book.primaryEdition
    val isbn = edition?.isbn13.orEmpty()
    val sameEdition = hit.exactIsbn && isbn.isNotBlank() && isEquivalentIsbn(isbn, hit.isbn)
    return BookFormData(
        title = book.title,
        author = book.authors.ifEmpty {
            hit.authors.split(';').map { it.trim() }.filter(String::isNotBlank)
        }.joinToString("; "),
        description = book.description.ifBlank { hit.description },
        seriesName = book.seriesName.orEmpty().ifBlank { hit.seriesName.orEmpty() },
        seriesOrder = book.seriesOrder ?: hit.seriesOrder.takeIf { sameEdition },
        genres = book.genres,
        tags = book.tags,
        publisher = edition?.publisher.orEmpty().ifBlank {
            if (sameEdition) hit.publisher else ""
        },
        isbn = isbn, // never guess ISBN from work-level matches
        publicationYear = edition?.publicationYear ?: hit.publicationYear.takeIf { sameEdition },
        binding = edition?.binding ?: org.example.project.core.model.BookBinding.UNKNOWN,
        coverUrl = edition?.coverUrl ?: hit.coverUrl, // user must explicitly approve
        wishlistOnly = book.tracking.isWishlisted && book.copies.isEmpty(),
    )
}

internal fun enrichmentChanges(book: LibraryBook, next: BookFormData): List<String> = buildList {
    if (book.authors.isEmpty() && next.author.isNotBlank()) add("autor")
    if (book.description.isBlank() && next.description.isNotBlank()) add("opis")
    if (book.primaryEdition?.publisher.isNullOrBlank() && next.publisher.isNotBlank()) add("wydawnictwo")
    if (book.primaryEdition?.publicationYear == null && next.publicationYear != null) add("rok wydania")
    if (book.primaryEdition?.coverUrl == null && next.coverUrl != null) add("okładka")
    if (book.seriesName.isNullOrBlank() && next.seriesName.isNotBlank()) add("seria")
    if (book.seriesOrder == null && next.seriesOrder != null) add("numer tomu")
}
