package org.example.project.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookEdition
import org.example.project.core.model.BookFormData
import org.example.project.core.model.LibraryBook
import org.example.project.db.LibraryDatabase
import java.io.File
import java.sql.DriverManager
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LibraryCollectionsTest {
    private fun open(file: File): SqlDelightLibraryRepository =
        SqlDelightLibraryRepository(
            JdbcSqliteDriver("jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema)
        )

    @Test
    fun multiShelfMembershipSeriesOrderAndChangesSurviveRestart() = runBlocking {
        val file = File.createTempFile("biblioteka-collections-", ".db")
        try {
            val repo = open(file)
            repo.addCollection("Fantasy", "Ulubione światy")
            repo.addCollection("Prezent", "")
            val fantasy = repo.collections.value.first { it.name == "Fantasy" }
            val present = repo.collections.value.first { it.name == "Prezent" }
            repo.saveBook(
                LibraryBook(
                    id = "book-1", title = "Pierwszy tom", authors = listOf("Autor"),
                    seriesName = "Trylogia", seriesOrder = 1,
                    editions = listOf(BookEdition("edition-1")),
                    copies = listOf(BookCopy("copy-1", "edition-1")),
                    primaryEditionId = "edition-1",
                )
            )
            repo.setBookCollections("book-1", setOf(fantasy.id, present.id))
            repo.updateBookWithPrimaryEdition(
                "book-1",
                BookFormData(title = "Nowy tytuł", author = "Autor",
                    seriesName = "Trylogia", seriesOrder = 2),
            )
            repo.updateCollection(fantasy.id, "Fantastyka", "Nowa nazwa")
            repo.close()

            val reopened = open(file)
            val book = reopened.books.value.single()
            assertEquals("Nowy tytuł", book.title)
            assertEquals("Trylogia", book.seriesName)
            assertEquals(2, book.seriesOrder)
            assertEquals(setOf(fantasy.id, present.id), book.collectionIds)
            assertEquals(1, book.ownedCopyCount)
            assertEquals(2, reopened.collections.value.size)
            assertEquals("Fantastyka", reopened.collections.value.first { it.id == fantasy.id }.name)
            reopened.deleteCollection(present.id)
            assertEquals(setOf(fantasy.id), reopened.books.value.single().collectionIds)
            assertEquals(1, reopened.books.value.single().ownedCopyCount)
            reopened.deleteBook("book-1")
            assertTrue(reopened.books.value.isEmpty())
            assertEquals(1, reopened.collections.value.size)
            reopened.close()
        } finally {
            file.delete()
        }
    }

    @Test
    fun migrationV3KeepsExistingBooksAndLoans() {
        val file = File.createTempFile("biblioteka-series-migrate-", ".db")
        try {
            Class.forName("org.sqlite.JDBC")
            DriverManager.getConnection("jdbc:sqlite:" + file.absolutePath).use { db ->
                db.createStatement().use { statement ->
                    val sql = listOf(
                        "CREATE TABLE books (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, " +
                            "description TEXT NOT NULL DEFAULT '', series_name TEXT, " +
                            "primary_edition_id TEXT, updated_at INTEGER NOT NULL DEFAULT 0)",
                        "CREATE TABLE book_authors (book_id TEXT NOT NULL, sort_order INTEGER NOT NULL, " +
                            "author_name TEXT NOT NULL, PRIMARY KEY(book_id, sort_order))",
                        "CREATE TABLE editions (id TEXT NOT NULL PRIMARY KEY, book_id TEXT NOT NULL, " +
                            "isbn13 TEXT, publisher TEXT, publication_year INTEGER, binding TEXT NOT NULL, " +
                            "cover_url TEXT, placeholder_style TEXT NOT NULL)",
                        "CREATE TABLE copies (id TEXT NOT NULL PRIMARY KEY, edition_id TEXT NOT NULL, " +
                            "ownership TEXT NOT NULL, location TEXT, lent_out INTEGER NOT NULL DEFAULT 0)",
                        "CREATE TABLE book_tracking (book_id TEXT NOT NULL PRIMARY KEY, " +
                            "is_wishlisted INTEGER NOT NULL DEFAULT 0, " +
                            "reading_status TEXT NOT NULL DEFAULT 'UNREAD', " +
                            "current_page INTEGER NOT NULL DEFAULT 0, " +
                            "total_pages INTEGER NOT NULL DEFAULT 0, " +
                            "rating INTEGER NOT NULL DEFAULT 0, " +
                            "updated_at INTEGER NOT NULL DEFAULT 0)",
                        "CREATE TABLE loans (id TEXT NOT NULL PRIMARY KEY, " +
                            "copy_id TEXT NOT NULL, borrower TEXT NOT NULL, " +
                            "lent_at INTEGER NOT NULL, due_at INTEGER, " +
                            "returned_at INTEGER, note TEXT NOT NULL DEFAULT '')",
                    )
                    sql.forEach { statement.executeUpdate(it) }
                    statement.executeUpdate(
                        "INSERT INTO books(id,title,series_name) VALUES('old','Stara książka','Cykl')"
                    )
                    statement.executeUpdate("PRAGMA user_version = 3")
                }
            }
            val repo = open(file)
            val book = repo.books.value.single()
            assertEquals("Stara książka", book.title)
            assertEquals("Cykl", book.seriesName)
            assertNull(book.seriesOrder)
            assertTrue(book.collectionIds.isEmpty())
            assertTrue(repo.collections.value.isEmpty())
            repo.close()
        } finally { file.delete() }
    }
}
