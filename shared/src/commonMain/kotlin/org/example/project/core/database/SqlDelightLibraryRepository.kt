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
import org.example.project.core.model.BookCollection
import org.example.project.core.sync.SyncSnapshot
import org.example.project.core.sync.SyncImportResult
import org.example.project.core.sync.bookSyncFingerprint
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
    private val shelfQueries = database.collectionsQueries
    private val syncQueries = database.syncStateQueries
    private val lock = Mutex()
    private val items = MutableStateFlow(readAll())
    private val shelves = MutableStateFlow(readCollections())

    override val books: StateFlow<List<LibraryBook>> = items
    override val collections: StateFlow<List<BookCollection>> = shelves

    /**
     * Three-way sync with a persisted shared baseline. Never blindly replace a local
     * book when both devices changed it since their last agreed snapshot.
     * First-time divergent copies (no baseline) are reported as conflicts.
     */
    override suspend fun importMissingFromLan(snapshot: SyncSnapshot): SyncImportResult =
        lock.withLock {
            require(snapshot.books.size <= 4000 && snapshot.collections.size <= 1000) {
                "Zbyt duży import"
            }
            require(snapshot.books.map { it.id }.distinct().size == snapshot.books.size &&
                snapshot.collections.map { it.id }.distinct().size == snapshot.collections.size) {
                "Pakiet zawiera powtórzone identyfikatory"
            }
            val localById = items.value.associateBy { it.id }
            val baselines = syncQueries.selectSyncBaselines().executeAsList()
                .associate { it.book_id to it.content_hash }

            val toAdd = mutableListOf<LibraryBook>()
            val toUpdate = mutableListOf<LibraryBook>()
            val agreed = mutableListOf<Pair<String, String>>()
            val conflicts = mutableListOf<String>()

            snapshot.books.forEach { remote ->
                require(remote.id.isNotBlank() && remote.title.isNotBlank())
                val remoteHash = bookSyncFingerprint(remote)
                val local = localById[remote.id]
                if (local == null) {
                    toAdd += remote
                    agreed += remote.id to remoteHash
                } else {
                    val localHash = bookSyncFingerprint(local)
                    val base = baselines[remote.id]
                    when {
                        localHash == remoteHash -> agreed += remote.id to localHash
                        base != null && base == localHash -> {
                            toUpdate += remote
                            agreed += remote.id to remoteHash
                        }
                        base != null && base == remoteHash -> {
                            // Our local changes are newer; the remote device will receive
                            // them when it imports this server's outgoing snapshot.
                        }
                        else -> conflicts += remote.title
                    }
                }
            }

            val incoming = toAdd + toUpdate
            val replacingIds = toUpdate.map { it.id }.toSet()
            val existingOutsideUpdate = items.value.filterNot { it.id in replacingIds }
            val usedEditionIds = existingOutsideUpdate.flatMap { it.editions }.map { it.id }.toSet()
            val usedCopyIds = existingOutsideUpdate.flatMap { it.copies }.map { it.id }.toSet()
            val usedLoanIds = existingOutsideUpdate.flatMap { it.loans }.map { it.id }.toSet()
            require(
                incoming.flatMap { it.editions }.map { it.id }.distinct().size ==
                    incoming.sumOf { it.editions.size } &&
                incoming.flatMap { it.copies }.map { it.id }.distinct().size ==
                    incoming.sumOf { it.copies.size } &&
                incoming.flatMap { it.loans }.map { it.id }.distinct().size ==
                    incoming.sumOf { it.loans.size } &&
                incoming.all { b ->
                    b.editions.none { it.id in usedEditionIds } &&
                        b.copies.none { it.id in usedCopyIds } &&
                        b.loans.none { it.id in usedLoanIds } &&
                        b.loans.filter { it.active }.groupBy { it.copyId }.all { it.value.size == 1 }
                }
            ) { "Kolizja identyfikatorów wydań, egzemplarzy lub wypożyczeń" }

            var newCollections = 0
            database.transaction {
                val map = mutableMapOf<String, String>()
                val knownById = shelves.value.associateBy { it.id }.toMutableMap()
                val knownByName = shelves.value.associateBy { it.name.lowercase() }.toMutableMap()
                snapshot.collections.forEach { remote ->
                    require(remote.id.isNotBlank() && remote.name.isNotBlank())
                    val local = knownById[remote.id] ?: knownByName[remote.name.lowercase()]
                    if (local != null) {
                        map[remote.id] = local.id
                    } else {
                        val record = remote.copy(name = remote.name.take(100),
                            description = remote.description.take(500))
                        shelfQueries.insertCollection(
                            record.id, record.name, record.description, record.createdAtMillis,
                        )
                        knownById[record.id] = record
                        knownByName[record.name.lowercase()] = record
                        map[remote.id] = remote.id
                        newCollections++
                    }
                }
                incoming.forEach { remote ->
                    if (remote.id in replacingIds) {
                        loanQueries.deleteLoansForBook(remote.id)
                        queries.deleteCopiesForBook(remote.id)
                        queries.deleteEditionsForBook(remote.id)
                        queries.deleteAuthorsForBook(remote.id)
                        // UPDATE does not delete children via ON DELETE triggers.
                        queries.updateBookMetadata(
                            title = remote.title, description = remote.description,
                            series_name = remote.seriesName,
                            series_order = remote.seriesOrder?.toLong(),
                            updated_at = currentTimeMillis(), id = remote.id,
                        )
                        queries.setPrimaryEdition(remote.primaryEditionId, currentTimeMillis(), remote.id)
                    } else {
                        queries.upsertBook(
                            id = remote.id, title = remote.title, description = remote.description,
                            series_name = remote.seriesName,
                            series_order = remote.seriesOrder?.toLong(),
                            primary_edition_id = remote.primaryEditionId,
                            updated_at = currentTimeMillis(),
                        )
                    }
                    remote.authors.forEachIndexed { idx, author ->
                        queries.insertAuthor(remote.id, idx.toLong(), author)
                    }
                    remote.editions.forEach { edition ->
                        queries.insertEdition(
                            id = edition.id, book_id = remote.id, isbn13 = edition.isbn13,
                            publisher = edition.publisher,
                            publication_year = edition.publicationYear?.toLong(),
                            binding = edition.binding.name,
                            cover_url = edition.coverUrl,
                            placeholder_style = edition.placeholderStyle.name,
                        )
                    }
                    remote.copies.forEach { copy ->
                        queries.insertCopy(
                            copy.id, copy.editionId, copy.ownership.name, copy.location,
                            if (copy.lentOut) 1L else 0L,
                        )
                    }
                    remote.loans.sortedBy { it.active }.forEach { loan ->
                        loanQueries.insertLoan(
                            loan.id, loan.copyId, loan.borrower,
                            loan.lentAtMillis, loan.dueAtMillis, loan.note,
                        )
                        loan.returnedAtMillis?.let { loanQueries.finishLoan(it, loan.id) }
                    }
                    writeTracking(remote.id, remote.tracking)
                    shelfQueries.deleteMembershipForBook(remote.id)
                    remote.collectionIds.mapNotNull { map[it] }.distinct().forEach {
                        shelfQueries.insertMembership(it, remote.id)
                    }
                }
                agreed.forEach { (id, hash) ->
                    syncQueries.upsertSyncBaseline(id, hash)
                }
            }
            items.value = readAll()
            shelves.value = readCollections()
            SyncImportResult(
                importedBooks = toAdd.size,
                importedCollections = newCollections,
                skippedExistingBooks = snapshot.books.size - toAdd.size - toUpdate.size,
                updatedBooks = toUpdate.size,
                conflictingTitles = conflicts,
            )
        }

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
                    series_order = book.seriesOrder?.toLong(),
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
                shelfQueries.deleteMembershipForBook(book.id)
                book.collectionIds.forEach { collectionId ->
                    require(shelves.value.any { it.id == collectionId }) {
                        "Nieznana kolekcja: $collectionId"
                    }
                    shelfQueries.insertMembership(collectionId, book.id)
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
                    series_order = if (changes.seriesName.isBlank()) null else changes.seriesOrder?.toLong(),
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

    override suspend fun addCollection(name: String, description: String) {
        val clean = name.trim()
        require(clean.isNotBlank() && clean.length <= 100) { "Nazwa półki musi mieć 1–100 znaków" }
        require(description.length <= 500) { "Opis półki jest zbyt długi" }
        lock.withLock {
            require(shelves.value.none { it.name.equals(clean, ignoreCase = true) }) {
                "Półka o tej nazwie już istnieje"
            }
            shelfQueries.insertCollection(newRecordId(), clean, description.trim(), currentTimeMillis())
            shelves.value = readCollections()
        }
    }

    override suspend fun updateCollection(collectionId: String, name: String, description: String) {
        val clean = name.trim()
        require(clean.isNotBlank() && clean.length <= 100) { "Nazwa półki musi mieć 1–100 znaków" }
        require(description.length <= 500) { "Opis półki jest zbyt długi" }
        lock.withLock {
            require(shelves.value.any { it.id == collectionId }) { "Nie znaleziono półki" }
            require(shelves.value.none { it.id != collectionId && it.name.equals(clean, true) }) {
                "Półka o tej nazwie już istnieje"
            }
            shelfQueries.updateCollection(clean, description.trim(), collectionId)
            shelves.value = readCollections()
        }
    }

    override suspend fun deleteCollection(collectionId: String) {
        lock.withLock {
            require(shelves.value.any { it.id == collectionId }) { "Nie znaleziono półki" }
            database.transaction {
                shelfQueries.deleteMembershipForCollection(collectionId)
                shelfQueries.deleteCollection(collectionId)
            }
            shelves.value = readCollections()
            items.value = readAll()
        }
    }

    override suspend fun setBookCollections(bookId: String, collectionIds: Set<String>) {
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            require(collectionIds.all { id -> shelves.value.any { it.id == id } }) {
                "Wybrano nieistniejącą półkę"
            }
            database.transaction {
                shelfQueries.deleteMembershipForBook(bookId)
                collectionIds.forEach { shelfQueries.insertMembership(it, bookId) }
                queries.setPrimaryEdition(book.primaryEditionId, currentTimeMillis(), bookId)
            }
            items.value = readAll()
        }
    }

    private fun readCollections(): List<BookCollection> =
        shelfQueries.selectCollections().executeAsList().map {
            BookCollection(
                id = it.id,
                name = it.name,
                description = it.description,
                createdAtMillis = it.created_at,
            )
        }

    override suspend fun deleteBook(bookId: String) {
        lock.withLock {
            val book = items.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Nie znaleziono książki")
            require(book.activeLoans.isEmpty() && book.copies.none { it.lentOut }) {
                "Najpierw zakończ wypożyczenia przed usunięciem książki"
            }
            database.transaction {
                syncQueries.deleteSyncBaseline(bookId)
                shelfQueries.deleteMembershipForBook(bookId)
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
        lock.withLock {
            items.value = readAll()
            shelves.value = readCollections()
        }
    }

    private fun readAll(): List<LibraryBook> {
        val membersByBook = shelfQueries.selectCollectionMembership().executeAsList().groupBy { it.book_id }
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
                seriesOrder = row.series_order?.toInt(),
                collectionIds = membersByBook[row.id].orEmpty().map { it.collection_id }.toSet(),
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
