package org.example.project.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.model.BookBinding
import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookEdition
import org.example.project.core.model.BookFormData
import org.example.project.core.model.LibraryBook
import org.example.project.db.LibraryDatabase
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibraryEditingTest {
    private fun open(file: File): SqlDelightLibraryRepository =
        SqlDelightLibraryRepository(
            JdbcSqliteDriver(
                "jdbc:sqlite:" + file.absolutePath,
                Properties(),
                LibraryDatabase.Schema,
            )
        )

    @Test
    fun editingBookAndEditionPreservesCopiesAndPersists() = runBlocking {
        val file = File.createTempFile("biblioteka-edit-", ".db")
        try {
            val repository = open(file)
            repository.saveBook(
                LibraryBook(
                    id = "b1", title = "Stary tytuł", authors = listOf("Stary autor"),
                    editions = listOf(
                        BookEdition("e1", isbn13 = "9780000000001"),
                        BookEdition("e2", publisher = "Inne wydawnictwo"),
                    ),
                    copies = listOf(
                        BookCopy("c1", "e1"), BookCopy("c2", "e1"), BookCopy("c3", "e2"),
                    ),
                    primaryEditionId = "e1",
                )
            )
            repository.updateBookWithPrimaryEdition(
                "b1",
                BookFormData(
                    title = "Nowy tytuł", author = "Pierwszy; Drugi",
                    description = "Opis", seriesName = "Seria",
                    publisher = "Nowy wydawca", isbn = "9781234567897",
                    publicationYear = 2024, binding = BookBinding.HARD,
                )
            )
            repository.updateEdition(
                "b1",
                BookEdition(
                    id = "e2",
                    publisher = "Poprawione wydawnictwo",
                    isbn13 = "9788324685849",
                    binding = BookBinding.SOFT,
                )
            )
            repository.close()

            val reopened = open(file)
            val book = reopened.books.value.single()
            assertEquals("Nowy tytuł", book.title)
            assertEquals(listOf("Pierwszy", "Drugi"), book.authors)
            assertEquals("Seria", book.seriesName)
            assertEquals(3, book.ownedCopyCount)
            assertEquals(2, book.editions.size)
            assertEquals("e1", book.primaryEditionId)
            assertEquals("Nowy wydawca", book.primaryEdition?.publisher)
            assertEquals("9781234567897", book.primaryEdition?.isbn13)
            assertEquals("Poprawione wydawnictwo", book.editions.single { it.id == "e2" }.publisher)
            reopened.close()
        } finally {
            file.delete()
        }
    }

    @Test
    fun deletingCopyAndPrimaryEditionReassignsCoverWithoutRemovingBook() = runBlocking {
        val file = File.createTempFile("biblioteka-delete-", ".db")
        try {
            val repository = open(file)
            repository.saveBook(
                LibraryBook(
                    id = "b1", title = "Książka", authors = emptyList(),
                    editions = listOf(BookEdition("e1"), BookEdition("e2")),
                    copies = listOf(BookCopy("c1", "e1"), BookCopy("c2", "e2")),
                    primaryEditionId = "e2",
                )
            )
            repository.deleteCopy("b1", "c1")
            assertEquals(1, repository.books.value.single().ownedCopyCount)
            repository.deleteEdition("b1", "e2")
            val remaining = repository.books.value.single()
            assertEquals(0, remaining.ownedCopyCount)
            assertEquals(1, remaining.editions.size)
            assertEquals("e1", remaining.primaryEditionId)
            repository.deleteEdition("b1", "e1")
            assertEquals(0, repository.books.value.single().editions.size)
            repository.deleteBook("b1")
            assertTrue(repository.books.value.isEmpty())
            repository.close()
        } finally {
            file.delete()
        }
    }
}
