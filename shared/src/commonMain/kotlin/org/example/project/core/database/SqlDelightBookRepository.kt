package org.example.project.core.database

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.example.project.core.model.BookBinding
import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookEdition
import org.example.project.core.model.CopyOwnership
import org.example.project.core.model.CoverStyle
import org.example.project.core.model.LibraryBook
import org.example.project.core.platform.newLibraryId

class SqlDelightBookRepository(
    private val database: LibraryDatabase,
) : BookRepository {
    private val queries = database.libraryQueries

    override fun observeBooks(): Flow<List<LibraryBook>> =
        queries.selectBooks()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows ->
                withContext(Dispatchers.IO) {
                    rows.map { book ->
                        val editions = queries.selectEditionsByBook(book.id)
                            .executeAsList().map { edition ->
                                BookEdition(
                                    id = edition.id,
                                    isbn13 = edition.isbn13,
                                    publisher = edition.publisher,
                                    publicationYear = edition.publication_year?.toInt(),
                                    binding = BookBinding.valueOf(edition.binding),
                                    coverUrl = edition.cover_url,
                                    placeholderStyle = CoverStyle.valueOf(edition.placeholder_style),
                                )
                            }
                        val copies = queries.selectCopiesByBook(book.id)
                            .executeAsList().map { copy ->
                                BookCopy(
                                    id = copy.id,
                                    editionId = copy.edition_id,
                                    ownership = CopyOwnership.valueOf(copy.ownership),
                                    location = copy.location,
                                    lentOut = copy.lent_out != 0L,
                                )
                            }
                        LibraryBook(
                            id = book.id,
                            title = book.title,
                            authors = queries.selectAuthorsByBook(book.id).executeAsList(),
                            description = book.description,
                            seriesName = book.series_name,
                            editions = editions,
                            copies = copies,
                            primaryEditionId = book.primary_edition_id,
                        )
                    }
                }
            }

    override suspend fun addBook(title: String, author: String): String =
        withContext(Dispatchers.IO) {
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty()) { "Podaj tytuł książki." }
            val cleanAuthor = author.trim()
            require(cleanAuthor.isNotEmpty()) { "Podaj autora książki." }

            val bookId = newLibraryId()
            val editionId = newLibraryId()
            database.transaction {
                queries.insertBook(bookId, cleanTitle, "", null, editionId)
                queries.insertAuthor(bookId, 0L, cleanAuthor)
                queries.insertEdition(
                    id = editionId,
                    book_id = bookId,
                    sort_order = 0L,
                    isbn13 = null,
                    publisher = null,
                    publication_year = null,
                    binding = BookBinding.UNKNOWN.name,
                    cover_url = null,
                    placeholder_style = CoverStyle.NAVY.name,
                )
                queries.insertCopy(
                    newLibraryId(),
                    editionId,
                    CopyOwnership.OWNED.name,
                    null,
                    0L,
                )
            }
            bookId
        }

    override suspend fun addEdition(
        bookId: String,
        publisher: String,
        binding: BookBinding,
    ): String = withContext(Dispatchers.IO) {
        val editionId = newLibraryId()
        database.transaction {
            require(queries.selectBookById(bookId).executeAsOneOrNull() != null) {
                "Nie znaleziono książki."
            }
            val editions = queries.selectEditionsByBook(bookId).executeAsList()
            val styles = CoverStyle.entries
            queries.insertEdition(
                id = editionId,
                book_id = bookId,
                sort_order = editions.size.toLong(),
                isbn13 = null,
                publisher = publisher.trim().ifBlank { null },
                publication_year = null,
                binding = binding.name,
                cover_url = null,
                placeholder_style = styles[editions.size % styles.size].name,
            )
            queries.touchBook(bookId)
        }
        editionId
    }

    override suspend fun addCopy(bookId: String, editionId: String): String =
        withContext(Dispatchers.IO) {
            val copyId = newLibraryId()
            database.transaction {
                val edition = queries.selectEditionById(editionId).executeAsOneOrNull()
                require(edition != null && edition.book_id == bookId) {
                    "Wybrane wydanie nie należy do tej książki."
                }
                queries.insertCopy(copyId, editionId, CopyOwnership.OWNED.name, null, 0L)
                queries.touchBook(bookId)
            }
            copyId
        }

    override suspend fun setPrimaryEdition(bookId: String, editionId: String) {
        withContext(Dispatchers.IO) {
            database.transaction {
                val edition = queries.selectEditionById(editionId).executeAsOneOrNull()
                require(edition != null && edition.book_id == bookId) {
                    "Nie można wskazać wydania innej książki."
                }
                queries.updatePrimaryEdition(editionId, bookId)
            }
        }
    }

    override suspend fun deleteBook(bookId: String) {
        withContext(Dispatchers.IO) {
            queries.deleteBook(bookId)
        }
    }
}
