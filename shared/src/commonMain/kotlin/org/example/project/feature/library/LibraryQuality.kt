package org.example.project.feature.library

import org.example.project.core.catalog.isEquivalentIsbn
import org.example.project.core.model.LibraryBook

data class DuplicateSuggestion(
    val books: List<LibraryBook>,
    val reason: String,
    val exactIsbn: Boolean,
)

data class IncompleteBook(val book: LibraryBook, val missing: List<String>)

/** Conservative advisory checks. Nothing is ever merged or deleted automatically. */
fun findDuplicateSuggestions(books: List<LibraryBook>): List<DuplicateSuggestion> {
    // Normalize ISBN-10 and equivalent ISBN-13 to the same key.
    fun isbnKey(raw: String): String {
        val code = raw.uppercase().filter { it.isDigit() || it == 'X' }
        if (code.length == 13) return code
        if (code.length == 10 && code.take(9).all(Char::isDigit)) {
            val prefix = "978" + code.take(9)
            val checksum = (10 - prefix.mapIndexed { i, ch ->
                (ch - '0') * if (i % 2 == 0) 1 else 3
            }.sum() % 10) % 10
            return prefix + checksum
        }
        return code
    }
    val exactGroups = books.flatMap { book ->
        book.editions.mapNotNull { edition ->
            edition.isbn13?.takeIf { it.isNotBlank() }?.let { isbnKey(it) to book }
        }
    }.groupBy({ it.first }, { it.second })
        .filter { (isbn, group) -> isbn.length == 13 && group.map { it.id }.distinct().size > 1 }
        .map { (isbn, group) ->
            DuplicateSuggestion(group.distinctBy { it.id }, "Powtórzony ISBN: $isbn", true)
        }

    // A matching title and author suggests (not proves) the same work.
    fun key(text: String): String =
        text.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    val related = books.filter { it.title.isNotBlank() && it.authors.isNotEmpty() }
        .groupBy { key(it.title) + "|" + it.authors.map(::key).sorted().joinToString("|") }
        .values.filter { it.map(LibraryBook::id).distinct().size > 1 }
        .map { group ->
            DuplicateSuggestion(group, "Ten sam tytuł i autor — sprawdź wydania", false)
        }
    return (exactGroups + related)
        .distinctBy { it.books.map(LibraryBook::id).sorted().joinToString("|") }
        .sortedWith(compareByDescending<DuplicateSuggestion> { it.exactIsbn }
            .thenBy { it.books.firstOrNull()?.title.orEmpty() })
}

fun findIncompleteBooks(books: List<LibraryBook>): List<IncompleteBook> =
    books.mapNotNull { book ->
        val missing = buildList {
            if (book.authors.isEmpty()) add("autor")
            if (book.description.isBlank()) add("opis")
            if (book.editions.none { !it.isbn13.isNullOrBlank() }) add("ISBN")
            if (book.editions.none { !it.publisher.isNullOrBlank() }) add("wydawnictwo")
            if (book.editions.none { it.publicationYear != null }) add("rok wydania")
            if (book.editions.none { !it.coverUrl.isNullOrBlank() }) add("okładka")
            if (!book.seriesName.isNullOrBlank() && book.seriesOrder == null) add("numer tomu")
        }
        if (missing.isEmpty()) null else IncompleteBook(book, missing)
    }.sortedWith(compareByDescending<IncompleteBook> { it.missing.size }
        .thenBy { it.book.title })

/** Combined alert count should not double-count multiple pairs of one book. */
fun booksRequiringReview(books: List<LibraryBook>): Int {
    val duplicateIds = findDuplicateSuggestions(books).flatMap { it.books }.map { it.id }.toSet()
    val incompleteIds = findIncompleteBooks(books).map { it.book.id }.toSet()
    return (duplicateIds + incompleteIds).size
}
