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
import org.example.project.core.sync.collectionFingerprint
import org.example.project.core.sync.SyncDeletion
import org.example.project.core.sync.SyncResolution
import org.example.project.core.sync.SyncConflict
import org.example.project.core.sync.SyncConflictChoice
import org.example.project.core.sync.tombstoneFingerprint
import org.example.project.core.sync.encodeSyncSnapshot
import org.example.project.core.sync.decodeSyncSnapshot
import org.example.project.core.model.CopyOwnership
import org.example.project.core.model.BookTracking
import org.example.project.core.model.ReadingStatus
import org.example.project.core.model.BookFormData
import org.example.project.core.model.normalizeBookLabels
import org.example.project.db.LibraryDatabase

class SqlDelightLibraryRepository(private val driver: SqlDriver) : LibraryRepository {
    private val database = LibraryDatabase(driver)
    private val queries = database.catalogQueries
    private val trackingQueries = database.trackingQueries
    private val loanQueries = database.loansQueries
    private val shelfQueries = database.collectionsQueries
    private val syncQueries = database.syncStateQueries
    private val collectionSyncQueries = database.syncCollectionStateQueries
    private val conflictQueries = database.syncConflictQueries
    private val lock = Mutex()
    private val items = MutableStateFlow(readAll())
    private val shelves = MutableStateFlow(readCollections())

    override val books: StateFlow<List<LibraryBook>> = items
    override val collections: StateFlow<List<BookCollection>> = shelves
    private val conflictItems = MutableStateFlow(readSyncConflicts())
    override val syncConflicts: StateFlow<List<SyncConflict>> = conflictItems

    override suspend fun exportSyncSnapshot(): SyncSnapshot = lock.withLock {
        val tombstones = readTombstones()
        val pending = conflictQueries.selectSyncResolutions().executeAsList()
        val localBooks = items.value.associateBy { it.id }
        val deletedById = tombstones.associateBy { it.bookId }
        val resolutions = pending.mapNotNull { entry ->
            val chosen = localBooks[entry.book_id]?.let(::bookSyncFingerprint)
                ?: deletedById[entry.book_id]?.let(::tombstoneFingerprint)
            if (chosen == entry.chosen_local_hash) {
                SyncResolution(entry.book_id, entry.expected_remote_hash, chosen)
            } else null
        }
        SyncSnapshot(items.value, shelves.value, tombstones, resolutions)
    }

    private fun readTombstones(): List<SyncDeletion> =
        conflictQueries.selectDeletedBooks().executeAsList().map {
            SyncDeletion(it.book_id, it.expected_hash, it.deleted_at)
        }

    private fun readSyncConflicts(): List<SyncConflict> {
        val books = items.value.associateBy { it.id }
        val deleted = readTombstones().map { it.bookId }.toSet()
        return conflictQueries.selectSyncConflicts().executeAsList().map { record ->
            val incoming = record.remote_json?.let(::decodeSyncSnapshot)
            SyncConflict(
                bookId = record.book_id,
                localTitle = books[record.book_id]?.title,
                remoteTitle = incoming?.books?.firstOrNull()?.title,
                remoteDeleted = record.remote_deleted != 0L,
                localDeleted = record.book_id in deleted,
            )
        }
    }

    private fun writeBookLabels(bookId: String, genres: Set<String>, tags: Set<String>) {
        queries.deleteLabelsForBook(bookId)
        normalizeBookLabels(genres).forEach { queries.insertBookLabel(bookId, "genre", it) }
        normalizeBookLabels(tags).forEach { queries.insertBookLabel(bookId, "tag", it) }
    }

    private fun deleteStoredBookRows(id: String) {
        shelfQueries.deleteMembershipForBook(id)
        loanQueries.deleteLoansForBook(id)
        trackingQueries.deleteTracking(id)
        queries.deleteCopiesForBook(id)
        queries.deleteEditionsForBook(id)
        queries.deleteAuthorsForBook(id)
        queries.deleteLabelsForBook(id)
        queries.deleteBookById(id)
    }

    private fun writeImportedBook(
        book: LibraryBook,
        replace: Boolean,
        collectionIds: Set<String>,
    ) {
        if (replace) {
            loanQueries.deleteLoansForBook(book.id)
            queries.deleteCopiesForBook(book.id)
            queries.deleteEditionsForBook(book.id)
            queries.deleteAuthorsForBook(book.id)
            queries.updateBookMetadata(
                title = book.title,
                description = book.description,
                series_name = book.seriesName,
                series_order = book.seriesOrder?.toLong(),
                updated_at = currentTimeMillis(),
                id = book.id,
            )
            queries.setPrimaryEdition(book.primaryEditionId, currentTimeMillis(), book.id)
        } else {
            queries.upsertBook(
                id = book.id, title = book.title, description = book.description,
                series_name = book.seriesName, series_order = book.seriesOrder?.toLong(),
                primary_edition_id = book.primaryEditionId, updated_at = currentTimeMillis(),
            )
        }
        writeBookLabels(book.id, book.genres, book.tags)
        book.authors.forEachIndexed { index, author ->
            queries.insertAuthor(book.id, index.toLong(), author)
        }
        book.editions.forEach { e ->
            queries.insertEdition(
                id = e.id, book_id = book.id, isbn13 = e.isbn13, publisher = e.publisher,
                publication_year = e.publicationYear?.toLong(),
                binding = e.binding.name, cover_url = e.coverUrl,
                placeholder_style = e.placeholderStyle.name,
            )
        }
        book.copies.forEach { c ->
            queries.insertCopy(
                c.id, c.editionId, c.ownership.name, c.location,
                if (c.lentOut) 1L else 0L,
            )
        }
        book.loans.sortedBy { it.active }.forEach { l ->
            loanQueries.insertLoan(
                l.id, l.copyId, l.borrower, l.lentAtMillis, l.dueAtMillis, l.note,
            )
            l.returnedAtMillis?.let { loanQueries.finishLoan(it, l.id) }
        }
        writeTracking(book.id, book.tracking)
        shelfQueries.deleteMembershipForBook(book.id)
        collectionIds.forEach { shelfQueries.insertMembership(it, book.id) }
    }


    /**
     * Conservative three-way merge including tombstones. The only overwrite of
     * an independently edited copy is an EXPLICIT and conditional user decision.
     */
    override suspend fun importMissingFromLan(snapshot: SyncSnapshot): SyncImportResult =
        lock.withLock {
            require(snapshot.books.size <= 4000 && snapshot.collections.size <= 1000 &&
                snapshot.deletions.size <= 4000 && snapshot.resolutions.size <= 4000) {
                "Zbyt duży pakiet synchronizacji"
            }
            val bookIds = snapshot.books.map { it.id }
            val deletedIds = snapshot.deletions.map { it.bookId }
            require(bookIds.distinct().size == bookIds.size &&
                deletedIds.distinct().size == deletedIds.size &&
                bookIds.none { it in deletedIds } &&
                snapshot.collections.map { it.id }.distinct().size == snapshot.collections.size &&
                snapshot.resolutions.map { it.bookId }.distinct().size == snapshot.resolutions.size
            ) { "Duplikaty albo sprzeczne operacje w pakiecie" }

            val localById = items.value.associateBy { it.id }
            val tombstones = readTombstones().associateBy { it.bookId }
            val baselines = syncQueries.selectSyncBaselines().executeAsList()
                .associate { it.book_id to it.content_hash }

            val forced = snapshot.resolutions.filter { decision ->
                val localHash = localById[decision.bookId]?.let(::bookSyncFingerprint)
                    ?: tombstones[decision.bookId]?.let(::tombstoneFingerprint)
                val chosen = snapshot.books.firstOrNull { it.id == decision.bookId }
                    ?.let(::bookSyncFingerprint)
                    ?: snapshot.deletions.firstOrNull { it.bookId == decision.bookId }
                        ?.let(::tombstoneFingerprint)
                localHash == decision.expectedRemoteHash &&
                    chosen != null && chosen == decision.chosenLocalHash &&
                    (snapshot.deletions.none { it.bookId == decision.bookId } ||
                        localById[decision.bookId]?.let {
                            it.activeLoans.isEmpty() && it.copies.none { c -> c.lentOut }
                        } != false)
            }.map { it.bookId }.toSet()

            val toAdd = mutableListOf<LibraryBook>()
            val toUpdate = mutableListOf<LibraryBook>()
            val toDelete = mutableListOf<SyncDeletion>()
            val newMarkers = mutableListOf<SyncDeletion>()
            val agreed = mutableMapOf<String, String>()
            val agreedDeletions = mutableSetOf<String>()
            val remoteUnchanged = mutableSetOf<String>()
            val conflicts = mutableListOf<String>()
            val candidates = mutableListOf<Pair<String, SyncSnapshot>>()

            snapshot.books.forEach { remote ->
                require(remote.id.isNotBlank() && remote.title.isNotBlank())
                val remoteHash = bookSyncFingerprint(remote)
                val local = localById[remote.id]
                val marker = tombstones[remote.id]
                when {
                    local == null && marker == null -> {
                        toAdd += remote
                        agreed[remote.id] = remoteHash
                    }
                    local == null && marker != null && remote.id in forced -> {
                        toAdd += remote
                        agreed[remote.id] = remoteHash
                    }
                    local == null && marker != null && marker.expectedHash == remoteHash -> {
                        // The source still has the older book; return the tombstone.
                    }
                    local == null && marker != null -> {
                        conflicts += remote.title
                        candidates += remote.id to SyncSnapshot(listOf(remote), snapshot.collections)
                    }
                    local != null -> {
                        val localHash = bookSyncFingerprint(local)
                        val baseline = baselines[remote.id]
                        when {
                            remote.id in forced -> {
                                toUpdate += remote
                                agreed[remote.id] = remoteHash
                            }
                            localHash == remoteHash -> agreed[remote.id] = localHash
                            baseline != null && baseline == localHash -> {
                                toUpdate += remote
                                agreed[remote.id] = remoteHash
                            }
                            baseline != null && baseline == remoteHash -> {
                                // Locally newer; discard any obsolete older conflict candidate.
                                remoteUnchanged += remote.id
                            }
                            else -> {
                                conflicts += remote.title
                                candidates += remote.id to SyncSnapshot(listOf(remote), snapshot.collections)
                            }
                        }
                    }
                }
            }

            snapshot.deletions.forEach { marker ->
                require(marker.bookId.isNotBlank() && marker.expectedHash.length == 64)
                val local = localById[marker.bookId]
                val existing = tombstones[marker.bookId]
                if (local == null) {
                    if (existing == null) newMarkers += marker
                    else if (tombstoneFingerprint(existing) == tombstoneFingerprint(marker)) {
                        // The chosen deletion has reached the other device.
                        agreedDeletions += marker.bookId
                    }
                } else {
                    val allowed = local.activeLoans.isEmpty() && local.copies.none { it.lentOut }
                    if (allowed && (bookSyncFingerprint(local) == marker.expectedHash ||
                        marker.bookId in forced)) {
                        toDelete += marker
                    } else {
                        conflicts += local.title
                        candidates += marker.bookId to SyncSnapshot(emptyList(), emptyList(),
                            deletions = listOf(marker))
                    }
                }
            }

            val replacing = toUpdate.map { it.id }.toSet()
            val deleting = toDelete.map { it.bookId }.toSet()
            val incoming = toAdd + toUpdate
            val unaffected = items.value.filterNot { it.id in replacing || it.id in deleting }
            val editionsUsed = unaffected.flatMap { it.editions }.map { it.id }.toSet()
            val copiesUsed = unaffected.flatMap { it.copies }.map { it.id }.toSet()
            val loansUsed = unaffected.flatMap { it.loans }.map { it.id }.toSet()
            require(incoming.flatMap { it.editions }.map { it.id }.let { it.size == it.distinct().size } &&
                incoming.flatMap { it.copies }.map { it.id }.let { it.size == it.distinct().size } &&
                incoming.flatMap { it.loans }.map { it.id }.let { it.size == it.distinct().size } &&
                incoming.all { book ->
                    book.editions.none { it.id in editionsUsed } &&
                    book.copies.none { it.id in copiesUsed } &&
                    book.loans.none { it.id in loansUsed } &&
                    book.loans.filter { it.active }.groupBy { it.copyId }.all { it.value.size == 1 }
                }
            ) { "Kolizja identyfikatorów wydań, kopii lub wypożyczeń" }

            val shelfBaselines = collectionSyncQueries.selectCollectionBaselines()
                .executeAsList().associate { it.collection_id to it.content_hash }
            val shelfUpdates = mutableListOf<BookCollection>()
            val shelfAgreed = mutableMapOf<String, String>()
            val shelfConflicts = mutableListOf<String>()
            var addedCollections = 0
            database.transaction {
                val mapping = mutableMapOf<String, String>()
                val byId = shelves.value.associateBy { it.id }.toMutableMap()
                val byName = shelves.value.associateBy { it.name.lowercase() }.toMutableMap()
                snapshot.collections.forEach { remote ->
                    require(remote.id.isNotBlank() && remote.name.isNotBlank())
                    val existing = byId[remote.id] ?: byName[remote.name.lowercase()]
                    if (existing != null) {
                        mapping[remote.id] = existing.id
                        if (existing.id == remote.id) {
                            val localHash = collectionFingerprint(existing)
                            val remoteHash = collectionFingerprint(remote)
                            val base = shelfBaselines[existing.id]
                            when {
                                localHash == remoteHash -> shelfAgreed[existing.id] = localHash
                                base != null && base == localHash -> {
                                    val collision = byName[remote.name.lowercase()]
                                    if (collision == null || collision.id == existing.id) {
                                        shelfUpdates += remote
                                        byName.remove(existing.name.lowercase())
                                        byName[remote.name.lowercase()] = remote
                                        shelfAgreed[existing.id] = remoteHash
                                    } else shelfConflicts += remote.name
                                }
                                base != null && base == remoteHash -> Unit
                                else -> shelfConflicts += remote.name
                            }
                        }
                    } else {
                        val sanitized = remote.copy(
                            name = remote.name.take(100),
                            description = remote.description.take(500),
                        )
                        shelfQueries.insertCollection(
                            sanitized.id, sanitized.name, sanitized.description,
                            sanitized.createdAtMillis,
                        )
                        byId[sanitized.id] = sanitized
                        byName[sanitized.name.lowercase()] = sanitized
                        mapping[remote.id] = sanitized.id
                        shelfAgreed[remote.id] = collectionFingerprint(sanitized)
                        addedCollections++
                    }
                }
                shelfUpdates.forEach { remote ->
                    shelfQueries.updateCollection(remote.name, remote.description, remote.id)
                }
                shelfAgreed.forEach { (id, hash) ->
                    collectionSyncQueries.upsertCollectionBaseline(id, hash)
                }
                toDelete.forEach { deletion ->
                    deleteStoredBookRows(deletion.bookId)
                    conflictQueries.upsertDeletedBook(
                        deletion.bookId, deletion.expectedHash, deletion.deletedAt,
                    )
                    conflictQueries.deleteSyncConflict(deletion.bookId)
                    conflictQueries.deleteSyncResolution(deletion.bookId)
                }
                newMarkers.forEach { deletion ->
                    conflictQueries.upsertDeletedBook(
                        deletion.bookId, deletion.expectedHash, deletion.deletedAt,
                    )
                }
                incoming.forEach { remote ->
                    writeImportedBook(
                        remote,
                        replace = remote.id in replacing,
                        collectionIds = remote.collectionIds.mapNotNull { mapping[it] }.toSet(),
                    )
                    conflictQueries.deleteDeletedBook(remote.id)
                }
                agreed.forEach { (id, hash) ->
                    syncQueries.upsertSyncBaseline(id, hash)
                    conflictQueries.deleteSyncConflict(id)
                    conflictQueries.deleteSyncResolution(id)
                }
                toDelete.forEach {
                    syncQueries.deleteSyncBaseline(it.bookId)
                }
                (agreedDeletions + remoteUnchanged).forEach { id ->
                    conflictQueries.deleteSyncConflict(id)
                    conflictQueries.deleteSyncResolution(id)
                }
                candidates.forEach { (id, remote) ->
                    val book = localById[id]
                    val marker = tombstones[id]
                    val localHash = book?.let(::bookSyncFingerprint)
                        ?: marker?.let(::tombstoneFingerprint)
                        ?: ""
                    val remoteHash = remote.books.firstOrNull()?.let(::bookSyncFingerprint)
                        ?: remote.deletions.firstOrNull()?.let(::tombstoneFingerprint)
                        ?: ""
                    // Store the full candidate and its collection names, for later manual choice.
                    conflictQueries.upsertSyncConflict(
                        id, encodeSyncSnapshot(remote), remoteHash, localHash,
                        if (remote.deletions.isNotEmpty()) 1L else 0L,
                    )
                }
                // Only explicitly accepted decisions may be acknowledged.
                forced.filter { it in agreed || it in deleting }.forEach { id ->
                    conflictQueries.deleteSyncConflict(id)
                    conflictQueries.deleteSyncResolution(id)
                }
            }
            items.value = readAll()
            shelves.value = readCollections()
            conflictItems.value = readSyncConflicts()
            SyncImportResult(
                importedBooks = toAdd.size,
                importedCollections = addedCollections,
                updatedCollections = shelfUpdates.size,
                conflictingCollections = shelfConflicts.distinct(),
                skippedExistingBooks = snapshot.books.size - toAdd.size - toUpdate.size,
                updatedBooks = toUpdate.size,
                conflictingTitles = conflicts.distinct(),
                deletedBooks = toDelete.size,
                acceptedResolutions = forced.filter { id ->
                    id in agreed || id in deleting
                },
            )
        }

    override suspend fun resolveSyncConflict(bookId: String, choice: SyncConflictChoice) {
        lock.withLock {
            val record = conflictQueries.selectSyncConflicts().executeAsList()
                .firstOrNull { it.book_id == bookId }
                ?: throw IllegalArgumentException("Ten konflikt nie jest już aktualny")
            val local = items.value.firstOrNull { it.id == bookId }
            val marker = readTombstones().firstOrNull { it.bookId == bookId }
            val actualHash = local?.let(::bookSyncFingerprint)
                ?: marker?.let(::tombstoneFingerprint) ?: ""
            require(actualHash == record.local_hash) {
                "Książka zmieniła się od znalezienia konfliktu. Zsynchronizuj ponownie."
            }
            if (choice == SyncConflictChoice.KEEP_LOCAL) {
                conflictQueries.upsertSyncResolution(
                    bookId, record.remote_hash, record.local_hash,
                )
                conflictQueries.deleteSyncConflict(bookId)
            } else {
                val candidate = decodeSyncSnapshot(record.remote_json
                    ?: throw IllegalArgumentException("Nie zapisano wersji zdalnej"))
                database.transaction {
                    if (record.remote_deleted != 0L) {
                        val deletion = candidate.deletions.single()
                        require(local == null || (local.activeLoans.isEmpty() &&
                            local.copies.none { it.lentOut })) {
                            "Najpierw zakończ aktywne wypożyczenia."
                        }
                        if (local != null) deleteStoredBookRows(bookId)
                        conflictQueries.upsertDeletedBook(
                            bookId, deletion.expectedHash, deletion.deletedAt,
                        )
                        syncQueries.deleteSyncBaseline(bookId)
                    } else {
                        val remote = candidate.books.single()
                        val mapping = mutableMapOf<String, String>()
                        val existing = shelves.value
                        candidate.collections.forEach { collection ->
                            val localCollection = existing.firstOrNull {
                                it.id == collection.id ||
                                    it.name.equals(collection.name, ignoreCase = true)
                            }
                            if (localCollection != null) {
                                mapping[collection.id] = localCollection.id
                            } else {
                                shelfQueries.insertCollection(
                                    collection.id, collection.name.take(100),
                                    collection.description.take(500), collection.createdAtMillis,
                                )
                                mapping[collection.id] = collection.id
                            }
                        }
                        writeImportedBook(
                            remote, replace = local != null,
                            collectionIds = remote.collectionIds.mapNotNull { mapping[it] }.toSet(),
                        )
                        conflictQueries.deleteDeletedBook(bookId)
                        syncQueries.upsertSyncBaseline(bookId, bookSyncFingerprint(remote))
                    }
                    conflictQueries.deleteSyncConflict(bookId)
                    conflictQueries.deleteSyncResolution(bookId)
                }
            }
            items.value = readAll()
            shelves.value = readCollections()
            conflictItems.value = readSyncConflicts()
        }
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
                writeBookLabels(book.id, book.genres, book.tags)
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
                writeBookLabels(bookId, changes.genres, changes.tags)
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
                collectionSyncQueries.deleteCollectionBaseline(collectionId)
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
                val expected = syncQueries.selectSyncBaselines().executeAsList()
                    .firstOrNull { it.book_id == bookId }?.content_hash
                    ?: bookSyncFingerprint(book)
                conflictQueries.upsertDeletedBook(bookId, expected, currentTimeMillis())
                conflictQueries.deleteSyncConflict(bookId)
                conflictQueries.deleteSyncResolution(bookId)
                syncQueries.deleteSyncBaseline(bookId)
                shelfQueries.deleteMembershipForBook(bookId)
                loanQueries.deleteLoansForBook(bookId)
                trackingQueries.deleteTracking(bookId)
                queries.deleteCopiesForBook(bookId)
                queries.deleteEditionsForBook(bookId)
                queries.deleteAuthorsForBook(bookId)
                queries.deleteLabelsForBook(bookId)
                queries.deleteBookById(bookId)
            }
            items.value = readAll()
            conflictItems.value = readSyncConflicts()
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
            conflictItems.value = readSyncConflicts()
        }
    }

    private fun readAll(): List<LibraryBook> {
        val membersByBook = shelfQueries.selectCollectionMembership().executeAsList().groupBy { it.book_id }
        val authors = queries.selectAllAuthors().executeAsList().groupBy { it.book_id }
        val labels = queries.selectAllLabels().executeAsList().groupBy { it.book_id }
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
                genres = labels[row.id].orEmpty().filter { it.kind == "genre" }.map { it.label }.toSet(),
                tags = labels[row.id].orEmpty().filter { it.kind == "tag" }.map { it.label }.toSet(),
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
