package org.example.project.feature.library

import org.example.project.core.model.BookFormData
import org.example.project.core.model.LibraryBook
import org.example.project.core.catalog.isEquivalentIsbn

/** Local-only search. Avoid fuzzy matching ISBNs and very short queries. */
internal fun normalizedLibraryText(value: String): String =
    value.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .replace(Regex("\\s+"), " ").trim()

private fun distanceAtMost(left: String, right: String, maxDistance: Int): Boolean {
    if (kotlin.math.abs(left.length - right.length) > maxDistance) return false
    if (left == right) return true
    val previous = IntArray(right.length + 1) { it }
    val current = IntArray(right.length + 1)
    for (i in left.indices) {
        current[0] = i + 1
        var best = current[0]
        for (j in right.indices) {
            current[j + 1] = minOf(
                previous[j + 1] + 1,
                current[j] + 1,
                previous[j] + if (left[i] == right[j]) 0 else 1,
            )
            best = minOf(best, current[j + 1])
        }
        if (best > maxDistance) return false
        for (j in previous.indices) previous[j] = current[j]
    }
    return previous.last() <= maxDistance
}

internal fun fuzzyBookMatch(book: LibraryBook, query: String): Boolean {
    val text = normalizedLibraryText(query)
    if (text.isBlank()) return true
    val titles = (listOf(book.title, book.seriesName.orEmpty()) + book.authors +
        book.genres + book.tags + book.editions.map { it.publisher.orEmpty() })
    if (titles.any { normalizedLibraryText(it).contains(text) }) return true
    val isbnQuery = query.filter(Char::isDigit)
    if (isbnQuery.length >= 4 && book.editions.any { edition ->
            edition.isbn13?.filter(Char::isDigit)?.contains(isbnQuery) == true
        }) return true
    if (text.length < 4 || text.length > 70) return false
    val wanted = text.split(' ').filter(String::isNotBlank)
    val words = titles.flatMap { normalizedLibraryText(it).split(' ') }.filter { it.length >= 3 }
    if (words.isEmpty()) return false
    return wanted.all { needle ->
        words.any { candidate ->
            candidate.startsWith(needle) ||
                (needle.length >= 4 && distanceAtMost(
                    needle, candidate,
                    if (needle.length >= 8) 2 else 1,
                ))
        }
    }
}

/** Only certain ISBN duplicates and same-work candidates are suggested. */
internal data class BookDuplicateMatch(
    val book: LibraryBook,
    val editionId: String?,
    val exactIsbn: Boolean,
)

internal fun findBookDuplicates(
    books: List<LibraryBook>, form: BookFormData,
): List<BookDuplicateMatch> {
    val canonicalIsbn = form.isbn.uppercase().filter { it.isDigit() || it == 'X' }
    val name = normalizedLibraryText(form.title)
    val authors = form.authors().map(::normalizedLibraryText).filter(String::isNotBlank)
    return books.mapNotNull { book ->
        val edition = if (canonicalIsbn.isBlank()) null else book.editions.firstOrNull {
            it.isbn13?.let { known ->
                isEquivalentIsbn(known.uppercase(), canonicalIsbn)
            } == true
        }
        val sameTitle = name.isNotBlank() && normalizedLibraryText(book.title) == name
        val sameAuthor = authors.isEmpty() || book.authors.isEmpty() ||
            book.authors.any { listed ->
                val candidate = normalizedLibraryText(listed)
                candidate.isNotBlank() && authors.any { wanted ->
                    candidate == wanted || candidate.contains(wanted) || wanted.contains(candidate)
                }
            }
        when {
            edition != null -> BookDuplicateMatch(book, edition.id, true)
            sameTitle && sameAuthor -> BookDuplicateMatch(book, null, false)
            else -> null
        }
    }.sortedWith(compareByDescending<BookDuplicateMatch> { it.exactIsbn }
        .thenBy { it.book.title }).take(8)
}
