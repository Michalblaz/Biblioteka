package org.example.project.core.database

import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.example.project.core.model.BookBinding
import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookEdition
import org.example.project.core.model.CoverStyle
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.BookLoan
import org.example.project.core.model.CopyOwnership
import org.example.project.core.model.BookTracking
import org.example.project.core.model.ReadingStatus
import org.example.project.core.model.BookFormData
import org.example.project.db.LibraryDatabase

class SqlDelightLibraryRepository(private val driver: SqlDriver) : LibraryRepository {
    private val database = LibraryDatabase(driver)
    private val queries = database.catalogQueries
    private val trackingQueries = database.trackingQueries
    private val loanQueries = database.loansQueries
    private val lock = Mutex()
    private val items = MutableStateFlow(readAll())

    override val books: StateFlow<List<LibraryBook>> = items

    override suspend fun saveBook(book: LibraryBook) {
        lock.withLock {
            require(items.value.firstOrNull { it.id == book.id }?.loans.isNullOrEmpty()) {
                "Nie można nadpisywać książki z historią wypożyczeń"
            }
            database.transaction {
                loanQueries.deleteLoansForBook(book.id)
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
                writeTracking(book.id, book.tracking)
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


    override suspend fun updateBookWithPrimaryEdition(bookId: String, changes: BookFormData) {
        require(changes.title.isNotBlank()) { "Tytuł nie może być pusty" }
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            database.transaction {
                queries.updateBookMetadata(
                    title = changes.title.trim(),
                    description = changes.description.trim(),
                    series_name = changes.seriesName.trim().ifBlank { null },
                    updated_at = currentTimeMillis(),
                    id = bookId,
                )
                queries.deleteAuthorsForBook(bookId)
                changes.authors().forEachIndexed { index, author ->
                    queries.insertAuthor(bookId, index.toLong(), author)
                }
                val edition = book.primaryEdition
                if (edition != null) {
                    queries.updateEditionMetadata(
                        isbn13 = changes.isbn.trim().ifBlank { null },
                        publisher = changes.publisher.trim().ifBlank { null },
                        publication_year = changes.publicationYear?.toLong(),
                        binding = changes.binding.name,
                        cover_url = changes.coverUrl,
                        placeholder_style = edition.placeholderStyle.name,
                        id = edition.id,
                        book_id = bookId,
                    )
                }
            }
            items.value = readAll()
        }
    }

    override suspend fun updateEdition(bookId: String, edition: BookEdition) {
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            require(book.editions.any { it.id == edition.id }) {
                "To wydanie nie należy do wybranej książki"
            }
            database.transaction {
                queries.updateEditionMetadata(
                    isbn13 = edition.isbn13,
                    publisher = edition.publisher,
                    publication_year = edition.publicationYear?.toLong(),
                    binding = edition.binding.name,
                    cover_url = edition.coverUrl,
                    placeholder_style = edition.placeholderStyle.name,
                    id = edition.id,
                    book_id = bookId,
                )
                queries.setPrimaryEdition(book.primaryEditionId, currentTimeMillis(), bookId)
            }
            items.value = readAll()
        }
    }

    override suspend fun deleteEdition(bookId: String, editionId: String) {
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            require(book.editions.any { it.id == editionId }) {
                "To wydanie nie należy do wybranej książki"
            }
            require(book.copies.none { it.editionId == editionId && it.lentOut } &&
                book.loans.none { loan ->
                    loan.active && book.copies.any { it.id == loan.copyId && it.editionId == editionId }
                }) { "Najpierw zwróć wypożyczone egzemplarze tego wydania" }
            val remaining = book.editions.filterNot { it.id == editionId }
            val newPrimary = if (book.primaryEdition?.id == editionId) {
                remaining.firstOrNull()?.id
            } else {
                book.primaryEditionId
            }
            database.transaction {
                loanQueries.deleteLoansForEdition(editionId)
                queries.deleteEditionCopies(editionId)
                queries.deleteEdition(editionId, bookId)
                queries.setPrimaryEdition(newPrimary, currentTimeMillis(), bookId)
            }
            items.value = readAll()
        }
    }

    override suspend fun deleteCopy(bookId: String, copyId: String) {
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            val copy = book.copies.firstOrNull { it.id == copyId }
                ?: throw IllegalArgumentException("Nie znaleziono egzemplarza")
            require(!copy.lentOut && book.loans.none { it.copyId == copyId && it.active }) {
                "Najpierw zakończ wypożyczenie tego egzemplarza"
            }
            database.transaction {
                loanQueries.deleteLoansForCopy(copyId)
                queries.deleteCopy(copyId, copy.editionId)
                queries.setPrimaryEdition(book.primaryEditionId, currentTimeMillis(), bookId)
            }
            items.value = readAll()
        }
    }

    override suspend fun setTracking(bookId: String, tracking: BookTracking) {
        lock.withLock {
            require(items.value.any { it.id == bookId }) { "Nie znaleziono książki" }
            database.transaction {
                writeTracking(bookId, tracking)
                queries.setPrimaryEdition(
                    items.value.first { it.id == bookId }.primaryEditionId,
                    currentTimeMillis(),
                    bookId,
                )
            }
            items.value = readAll()
        }
    }

    private fun writeTracking(bookId: String, tracking: BookTracking) {
        trackingQueries.upsertTracking(
            book_id = bookId,
            is_wishlisted = if (tracking.isWishlisted) 1L else 0L,
            reading_status = tracking.readingStatus.name,
            current_page = tracking.currentPage.toLong(),
            total_pages = tracking.totalPages.toLong(),
            rating = tracking.rating.toLong(),
            updated_at = currentTimeMillis(),
        )
    }

    override suspend fun lendCopy(
        bookId: String,
        copyId: String,
        borrower: String,
        dueAtMillis: Long?,
        note: String,
    ) {
        val name = borrower.trim()
        require(name.isNotEmpty()) { "Podaj osobę wypożyczającą" }
        require(name.length <= 120) { "Nazwa osoby jest za długa" }
        require(note.length <= 1000) { "Notatka jest za długa" }
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            val copy = book.copies.firstOrNull { it.id == copyId }
                ?: throw IllegalArgumentException("Nie znaleziono egzemplarza")
            require(copy.ownership == CopyOwnership.OWNED) {
                "Można wypożyczać tylko własne egzemplarze"
            }
            require(!copy.lentOut && book.loans.none { it.copyId == copyId && it.active }) {
                "Ten egzemplarz jest już wypożyczony"
            }
            val now = currentTimeMillis()
            require(dueAtMillis == null || dueAtMillis >= now) {
                "Termin zwrotu nie może być wcześniejszy niż data wypożyczenia"
            }
            database.transaction {
                loanQueries.insertLoan(
                    id = newRecordId(),
                    copy_id = copyId,
                    borrower = name,
                    lent_at = now,
                    due_at = dueAtMillis,
                    note = note.trim(),
                )
                loanQueries.setCopyLentOut(1L, copyId)
                queries.setPrimaryEdition(book.primaryEditionId, now, bookId)
            }
            items.value = readAll()
        }
    }

    override suspend fun returnLoan(bookId: String, loanId: String) {
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            val loan = book.loans.firstOrNull { it.id == loanId && it.active }
                ?: throw IllegalArgumentException("To wypożyczenie jest już zakończone")
            val now = currentTimeMillis()
            database.transaction {
                loanQueries.finishLoan(now, loanId)
                loanQueries.setCopyLentOut(0L, loan.copyId)
                queries.setPrimaryEdition(book.primaryEditionId, now, bookId)
            }
            items.value = readAll()
        }
    }

    override suspend fun deleteBook(bookId: String) {
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            require(book.activeLoans.isEmpty() && book.copies.none { it.lentOut }) {
                "Najpierw zakończ wypożyczenia przed usunięciem książki"
            }
            database.transaction {
                loanQueries.deleteLoansForBook(bookId)
                trackingQueries.deleteTracking(bookId)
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
        val trackingByBook = trackingQueries.selectAllTracking().executeAsList().associateBy { it.book_id }
        val loansByCopy = loanQueries.selectAllLoans().executeAsList().groupBy { it.copy_id }
        return queries.selectAllBooks().executeAsList().map { row ->
            val editionRows = editions[row.id].orEmpty()
            LibraryBook(
                id = row.id,
                title = row.title,
                description = row.description,
                seriesName = row.series_name,
                primaryEditionId = row.primary_edition_id,
                loans = editionRows.flatMap { edition ->
                    copies[edition.id].orEmpty().flatMap { copy ->
                        loansByCopy[copy.id].orEmpty().map { loan ->
                            BookLoan(
                                id = loan.id,
                                copyId = loan.copy_id,
                                borrower = loan.borrower,
                                lentAtMillis = loan.lent_at,
                                dueAtMillis = loan.due_at,
                                returnedAtMillis = loan.returned_at,
                                note = loan.note,
                            )
                        }
                    }
                }.sortedByDescending { it.lentAtMillis },
                tracking = trackingByBook[row.id]?.let {
                    BookTracking(
                        isWishlisted = it.is_wishlisted != 0L,
                        readingStatus = ReadingStatus.valueOf(it.reading_status),
                        currentPage = it.current_page.toInt(),
                        totalPages = it.total_pages.toInt(),
                        rating = it.rating.toInt(),
                    )
                } ?: BookTracking(),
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
