package org.example.project.core.database

import kotlinx.coroutines.flow.StateFlow
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.BookTracking
import org.example.project.core.model.BookLoan
import org.example.project.core.model.BookCollection
import org.example.project.core.sync.SyncSnapshot
import org.example.project.core.sync.SyncImportResult
import org.example.project.core.sync.SyncConflict
import org.example.project.core.sync.SyncConflictChoice
import org.example.project.core.model.BookEdition
import org.example.project.core.model.BookFormData

/** Interfejs repozytorium lokalnego. Warstwa sync powstanie w późniejszym etapie. */
interface LibraryRepository {
    val books: StateFlow<List<LibraryBook>>
    val collections: StateFlow<List<BookCollection>>
    val syncConflicts: StateFlow<List<SyncConflict>>
    suspend fun exportSyncSnapshot(): SyncSnapshot
    suspend fun resolveSyncConflict(bookId: String, choice: SyncConflictChoice)
    suspend fun importMissingFromLan(snapshot: SyncSnapshot): SyncImportResult
    suspend fun saveBook(book: LibraryBook)
    suspend fun addEdition(bookId: String, edition: org.example.project.core.model.BookEdition, firstCopy: org.example.project.core.model.BookCopy)
    suspend fun addCopy(bookId: String, copy: org.example.project.core.model.BookCopy)
    suspend fun updateBookWithPrimaryEdition(bookId: String, changes: BookFormData)
    suspend fun updateEdition(bookId: String, edition: BookEdition)
    suspend fun deleteEdition(bookId: String, editionId: String)
    suspend fun deleteCopy(bookId: String, copyId: String)
    suspend fun setTracking(bookId: String, tracking: BookTracking)
    suspend fun lendCopy(bookId: String, copyId: String, borrower: String, dueAtMillis: Long?, note: String)
    suspend fun returnLoan(bookId: String, loanId: String)
    suspend fun addCollection(name: String, description: String = "")
    suspend fun updateCollection(collectionId: String, name: String, description: String = "")
    suspend fun deleteCollection(collectionId: String)
    suspend fun setBookCollections(bookId: String, collectionIds: Set<String>)
    suspend fun deleteBook(bookId: String)
    suspend fun setPrimaryEdition(bookId: String, editionId: String)
    suspend fun refresh()
    fun close()
}

/** Identyfikator stabilny pomiędzy urządzeniami. */
expect fun newRecordId(): String

/** Znacznik aktualizacji dla przyszłej synchronizacji. */
expect fun currentTimeMillis(): Long
