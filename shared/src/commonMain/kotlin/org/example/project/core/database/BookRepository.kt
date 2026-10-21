package org.example.project.core.database

import kotlinx.coroutines.flow.Flow
import org.example.project.core.model.BookBinding
import org.example.project.core.model.LibraryBook

interface BookRepository {
    fun observeBooks(): Flow<List<LibraryBook>>

    suspend fun addBook(title: String, author: String): String

    suspend fun addEdition(
        bookId: String,
        publisher: String,
        binding: BookBinding,
    ): String

    suspend fun addCopy(bookId: String, editionId: String): String

    suspend fun setPrimaryEdition(bookId: String, editionId: String)

    suspend fun deleteBook(bookId: String)
}
