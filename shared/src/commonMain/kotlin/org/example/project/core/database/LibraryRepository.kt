package org.example.project.core.database

import kotlinx.coroutines.flow.StateFlow
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.BookTracking
import org.example.project.core.model.BookLoan
import org.example.project.core.model.BookEdition
import org.example.project.core.model.BookFormData

/** Interfejs repozytorium lokalnego. Warstwa sync powstanie w późniejszym etapie. */
interface LibraryRepository {
    val books: StateFlow<List<LibraryBook>>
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
    suspend fun deleteBook(bookId: String)
    suspend fun setPrimaryEdition(bookId: String, editionId: String)
    suspend fun refresh()
    fun close()
}

/** Identyfikator stabilny pomiędzy urządzeniami. */
expect fun newRecordId(): String

/** Znacznik aktualizacji dla przyszłej synchronizacji. */
expect fun currentTimeMillis(): Long
