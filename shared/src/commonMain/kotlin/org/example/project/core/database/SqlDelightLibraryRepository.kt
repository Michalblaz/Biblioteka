package org.example.project.core.database

import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.example.project.core.model.BookBinding
import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookEdition
import org.example.project.core.model.CopyOwnership
import org.example.project.core.model.CoverStyle
import org.example.project.core.model.LibraryBook
import org.example.project.db.LibraryDatabase

class SqlDelightLibraryRepository(private val driver: SqlDriver) : LibraryRepository {
    private val database = LibraryDatabase(driver)
    private val queries = database.catalogQueries
    private val lock = Mutex()
    private val items = MutableStateFlow(readAll())

    override val books: StateFlow<List<LibraryBook>> = items

    override suspend fun saveBook(book: LibraryBook) {
        lock.withLock {
            database.transaction {
                queries.deleteCopiesForBook(book.id)
                queries.deleteEditionsForBook(book.id)
                queries.deleteAuthorsForBook(book.id)
                queries.upsertBook(
                    id = book.id,
                    title = book.title,
                    description = book.description,
                    series_name = book.seriesName,
                    primary_edition_id = book.primaryEditionId,
                    updated_at = currentTimeMillis(),
                )
                book.authors.forEachIndexed { index, author ->
                    queries.insertAuthor(book.id, index.toLong(), author)
                }
                book.editions.forEach { edition ->
                    queries.insertEdition(
                        id = edition.id, book_id = book.id,
                        isbn13 = edition.isbn13, publisher = edition.publisher,
                        publication_year = edition.publicationYear?.toLong(),
                        binding = edition.binding.name, cover_url = edition.coverUrl,
                        placeholder_style = edition.placeholderStyle.name,
                    )
                }
                book.copies.forEach { copy ->
                    queries.insertCopy(
                        id = copy.id, edition_id = copy.editionId,
                        ownership = copy.ownership.name, location = copy.location,
                        lent_out = if (copy.lentOut) 1L else 0L,
                    )
                }
            }
            items.value = readAll()
        }
    }

    override suspend fun addEdition(bookId: String, edition: BookEdition, firstCopy: BookCopy) {
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            require(firstCopy.editionId == edition.id) { "Egzemplarz wskazuje inne wydanie" }
            require(book.editions.none { it.id == edition.id }) { "Wydanie już istnieje" }
            database.transaction {
                queries.insertEdition(
                    id = edition.id, book_id = bookId,
                    isbn13 = edition.isbn13, publisher = edition.publisher,
                    publication_year = edition.publicationYear?.toLong(),
                    binding = edition.binding.name, cover_url = edition.coverUrl,
                    placeholder_style = edition.placeholderStyle.name,
                )
                queries.insertCopy(
                    id = firstCopy.id, edition_id = firstCopy.editionId,
                    ownership = firstCopy.ownership.name, location = firstCopy.location,
                    lent_out = if (firstCopy.lentOut) 1L else 0L,
                )
                queries.setPrimaryEdition(book.primaryEditionId, currentTimeMillis(), bookId)
            }
            items.value = readAll()
        }
    }

    override suspend fun addCopy(bookId: String, copy: BookCopy) {
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            require(book.editions.any { it.id == copy.editionId }) {
                "Wydanie nie należy do tej książki"
            }
            database.transaction {
                queries.insertCopy(
                    id = copy.id, edition_id = copy.editionId,
                    ownership = copy.ownership.name, location = copy.location,
                    lent_out = if (copy.lentOut) 1L else 0L,
                )
                queries.setPrimaryEdition(book.primaryEditionId, currentTimeMillis(), bookId)
            }
            items.value = readAll()
        }
    }

    override suspend fun deleteBook(bookId: String) {
        lock.withLock {
            database.transaction {
                queries.deleteCopiesForBook(bookId)
                queries.deleteEditionsForBook(bookId)
                queries.deleteAuthorsForBook(bookId)
                queries.deleteBookById(bookId)
            }
            items.value = readAll()
        }
    }

    override suspend fun setPrimaryEdition(bookId: String, editionId: String) {
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            require(book.editions.any { it.id == editionId }) {
                "Wybrane wydanie nie należy do tej książki"
            }
            queries.setPrimaryEdition(editionId, currentTimeMillis(), bookId)
            items.value = readAll()
        }
    }

    override suspend fun refresh() {
        lock.withLock { items.value = readAll() }
    }

    private fun readAll(): List<LibraryBook> {
        val authors = queries.selectAllAuthors().executeAsList().groupBy { it.book_id }
        val editions = queries.selectAllEditions().executeAsList().groupBy { it.book_id }
        val copies = queries.selectAllCopies().executeAsList().groupBy { it.edition_id }
        return queries.selectAllBooks().executeAsList().map { row ->
            val editionRows = editions[row.id].orEmpty()
            LibraryBook(
                id = row.id,
                title = row.title,
                description = row.description,
                seriesName = row.series_name,
                primaryEditionId = row.primary_edition_id,
                authors = authors[row.id].orEmpty().map { it.author_name },
                editions = editionRows.map { edition ->
                    BookEdition(
                        id = edition.id, isbn13 = edition.isbn13,
                        publisher = edition.publisher,
                        publicationYear = edition.publication_year?.toInt(),
                        binding = BookBinding.valueOf(edition.binding),
                        coverUrl = edition.cover_url,
                        placeholderStyle = CoverStyle.valueOf(edition.placeholder_style),
                    )
                },
                copies = editionRows.flatMap { edition ->
                    copies[edition.id].orEmpty().map { copy ->
                        BookCopy(
                            id = copy.id, editionId = copy.edition_id,
                            ownership = CopyOwnership.valueOf(copy.ownership),
                            location = copy.location,
                            lentOut = copy.lent_out != 0L,
                        )
                    }
                },
            )
        }
    }

    override fun close() = driver.close()
}
