package org.example.project.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.example.project.core.model.BookBinding
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SqlDelightBookRepositoryTest {

    private fun driverFor(file: File) = JdbcSqliteDriver(
        "jdbc:sqlite:" + file.absolutePath,
        Properties(),
        LibraryDatabase.Schema,
    )

    @Test
    fun bookEditionsCopiesAndPrimaryCoverSurviveReopen() = runBlocking {
        val file = File.createTempFile("biblioteka-test-", ".sqlite")
        file.delete()
        try {
            val firstDriver = driverFor(file)
            val first = SqlDelightBookRepository(LibraryDatabase(firstDriver))
            val bookId = first.addBook("Testowa książka", "Autor Testowy")
            val secondEditionId = first.addEdition(
                bookId, "Drugie wydawnictwo", BookBinding.SOFT,
            )
            first.addCopy(bookId, secondEditionId)
            first.addCopy(bookId, secondEditionId)
            first.setPrimaryEdition(bookId, secondEditionId)
            firstDriver.close()

            val secondDriver = driverFor(file)
            val reopened = SqlDelightBookRepository(LibraryDatabase(secondDriver))
            val book = reopened.observeBooks().first().single()
            assertEquals(bookId, book.id)
            assertEquals(listOf("Autor Testowy"), book.authors)
            assertEquals(2, book.editions.size)
            assertEquals(3, book.ownedCopyCount)
            assertEquals(2, book.copiesForEdition(secondEditionId))
            assertEquals(secondEditionId, book.primaryEditionId)
            assertEquals("Drugie wydawnictwo", book.primaryEdition?.publisher)
            secondDriver.close()
        } finally {
            file.delete()
        }
    }

    @Test
    fun cannotAssignPrimaryCoverFromDifferentBook() = runBlocking {
        val file = File.createTempFile("biblioteka-test-", ".sqlite")
        file.delete()
        try {
            val driver = driverFor(file)
            val repository = SqlDelightBookRepository(LibraryDatabase(driver))
            val first = repository.addBook("Książka pierwsza", "Autorka")
            val second = repository.addBook("Książka druga", "Autor")
            val otherEditionId = repository.observeBooks().first()
                .first { it.id == second }.editions.single().id

            assertFailsWith<IllegalArgumentException> {
                repository.setPrimaryEdition(first, otherEditionId)
            }
            driver.close()
        } finally {
            file.delete()
        }
    }

    @Test
    fun deletingBookAlsoRemovesEditionsAndCopies() = runBlocking {
        val file = File.createTempFile("biblioteka-test-", ".sqlite")
        file.delete()
        try {
            val driver = driverFor(file)
            driver.execute(null, "PRAGMA foreign_keys = ON", 0)
            val repository = SqlDelightBookRepository(LibraryDatabase(driver))
            val id = repository.addBook("Do usunięcia", "Autor")
            repository.deleteBook(id)
            assertEquals(0, repository.observeBooks().first().size)
            driver.close()
        } finally {
            file.delete()
        }
    }
}
