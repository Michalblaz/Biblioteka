package org.example.project.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookEdition
import org.example.project.core.model.LibraryBook
import org.example.project.db.LibraryDatabase
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SqlDelightLibraryRepositoryTest {
    @Test
    fun persistingBookAndCoverChoiceSurvivesReopeningDatabase() = runBlocking {
        val file = File.createTempFile("biblioteka-test-", ".db")
        val url = "jdbc:sqlite:" + file.absolutePath
        try {
            val first = SqlDelightLibraryRepository(
                JdbcSqliteDriver(url, Properties(), LibraryDatabase.Schema)
            )
            val book = LibraryBook(
                id = "book-a",
                title = "Testowa książka",
                authors = listOf("Autor"),
                editions = listOf(BookEdition("edition-1"), BookEdition("edition-2")),
                copies = listOf(
                    BookCopy("copy-1", "edition-1"),
                    BookCopy("copy-2", "edition-1"),
                    BookCopy("copy-3", "edition-2"),
                ),
                primaryEditionId = "edition-1",
            )
            first.saveBook(book)
            first.addCopy("book-a", BookCopy("copy-4", "edition-1"))
            first.addEdition("book-a", BookEdition("edition-3"), BookCopy("copy-5", "edition-3"))
            first.setPrimaryEdition("book-a", "edition-2")
            first.close()

            val second = SqlDelightLibraryRepository(
                JdbcSqliteDriver(url, Properties(), LibraryDatabase.Schema)
            )
            val restored = second.books.value.single()
            assertEquals("Testowa książka", restored.title)
            assertEquals("edition-2", restored.primaryEditionId)
            assertEquals(3, restored.editions.size)
            assertEquals(5, restored.ownedCopyCount)
            second.close()
        } finally {
            assertTrue(file.delete() || !file.exists())
        }
    }
}
