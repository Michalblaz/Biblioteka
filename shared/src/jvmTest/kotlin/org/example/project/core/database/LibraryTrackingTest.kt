package org.example.project.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.model.BookEdition
import org.example.project.core.model.BookTracking
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.ReadingStatus
import org.example.project.db.LibraryDatabase
import java.io.File
import java.sql.DriverManager
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LibraryTrackingTest {
    private fun open(file: File): SqlDelightLibraryRepository =
        SqlDelightLibraryRepository(
            JdbcSqliteDriver("jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema)
        )

    @Test
    fun wishlistAndReadingProgressSurviveReopening() = runBlocking {
        val file = File.createTempFile("biblioteka-tracking-", ".db")
        try {
            val first = open(file)
            first.saveBook(
                LibraryBook(
                    id = "book", title = "W planach", authors = listOf("A. Autor"),
                    editions = listOf(BookEdition("edition")),
                    copies = emptyList(),
                    primaryEditionId = "edition",
                    tracking = BookTracking(isWishlisted = true),
                )
            )
            first.setTracking(
                "book",
                BookTracking(
                    isWishlisted = true, readingStatus = ReadingStatus.READING,
                    currentPage = 130, totalPages = 260, rating = 4,
                ),
            )
            first.close()

            val reopened = open(file)
            val result = reopened.books.value.single()
            assertEquals(0, result.ownedCopyCount)
            assertTrue(result.tracking.isWishlisted)
            assertEquals(ReadingStatus.READING, result.tracking.readingStatus)
            assertEquals(50, result.tracking.progressPercent)
            assertEquals(4, result.tracking.rating)
            reopened.setTracking("book", result.tracking.copy(isWishlisted = false))
            assertFalse(reopened.books.value.single().tracking.isWishlisted)
            reopened.deleteBook("book")
            assertTrue(reopened.books.value.isEmpty())
            reopened.close()
        } finally {
            file.delete()
        }
    }

    @Test
    fun migratesVersionOneDatabaseWithoutLosingBook() {
        val file = File.createTempFile("biblioteka-legacy-", ".db")
        try {
            Class.forName("org.sqlite.JDBC")
            DriverManager.getConnection("jdbc:sqlite:" + file.absolutePath).use { connection ->
                connection.createStatement().use { st ->
                    st.executeUpdate(
                        "CREATE TABLE books (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, " +
                        "description TEXT NOT NULL DEFAULT '', series_name TEXT, " +
                        "primary_edition_id TEXT, updated_at INTEGER NOT NULL DEFAULT 0)"
                    )
                    st.executeUpdate(
                        "CREATE TABLE book_authors (book_id TEXT NOT NULL, sort_order INTEGER NOT NULL, " +
                        "author_name TEXT NOT NULL, PRIMARY KEY(book_id, sort_order))"
                    )
                    st.executeUpdate(
                        "CREATE TABLE editions (id TEXT NOT NULL PRIMARY KEY, book_id TEXT NOT NULL, " +
                        "isbn13 TEXT, publisher TEXT, publication_year INTEGER, binding TEXT NOT NULL, " +
                        "cover_url TEXT, placeholder_style TEXT NOT NULL)"
                    )
                    st.executeUpdate(
                        "CREATE TABLE copies (id TEXT NOT NULL PRIMARY KEY, edition_id TEXT NOT NULL, " +
                        "ownership TEXT NOT NULL, location TEXT, lent_out INTEGER NOT NULL DEFAULT 0)"
                    )
                    st.executeUpdate("INSERT INTO books(id, title) VALUES ('legacy', 'Moja stara książka')")
                    st.executeUpdate("PRAGMA user_version = 1")
                }
            }
            val migrated = open(file)
            val book = migrated.books.value.single()
            assertEquals("Moja stara książka", book.title)
            assertEquals(BookTracking(), book.tracking)
            migrated.close()
        } finally {
            file.delete()
        }
    }
}
