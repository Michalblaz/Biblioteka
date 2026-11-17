package org.example.project.core.model

import org.example.project.core.database.newRecordId

/**
 * One book/edition/copy factory for desktop imports and acknowledged mobile saves.
 * IDs are created before the transaction, never reused after a failed attempt.
 */
fun createLibraryBook(form: BookFormData): LibraryBook {
    require(form.isValid()) { "Podaj tytuł i prawidłowy ISBN (lub pozostaw pusty)." }
    val bookId = newRecordId()
    val editionId = newRecordId()
    return LibraryBook(
        id = bookId,
        title = form.title.trim(),
        authors = form.authors(),
        description = form.description,
        seriesName = form.seriesName.ifBlank { null },
        seriesOrder = if (form.seriesName.isBlank()) null else form.seriesOrder,
        genres = form.genres,
        tags = form.tags,
        editions = listOf(
            BookEdition(
                id = editionId,
                publisher = form.publisher.ifBlank { null },
                isbn13 = form.isbn.ifBlank { null },
                publicationYear = form.publicationYear,
                binding = form.binding,
                coverUrl = form.coverUrl,
            ),
        ),
        copies = if (form.wishlistOnly) emptyList()
            else listOf(BookCopy(id = newRecordId(), editionId = editionId)),
        primaryEditionId = editionId,
        tracking = BookTracking(isWishlisted = form.wishlistOnly),
    )
}
