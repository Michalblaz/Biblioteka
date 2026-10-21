package org.example.project.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookEdition
import org.example.project.core.model.LibraryBook
import org.example.project.db.LibraryDatabase
import java.io.File
import java.sql.DriverManager
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LibraryLoansTest {
    private fun repo(file: File) = SqlDelightLibraryRepository(
        JdbcSqliteDriver("jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema)
    )

    private fun book() = LibraryBook(
        id = "book-one",
        title = "Książka testowa",
        authors = listOf("Autor"),
        editions = listOf(BookEdition("edition-one"), BookEdition("edition-two")),
        copies = listOf(BookCopy("copy-one", "edition-one"), BookCopy("copy-two", "edition-two")),
        primaryEditionId = "edition-one",
    )

    @Test
    fun lendingAndReturningAreAtomicAndHistorySurvivesReopen() = runBlocking {
        val file = File.createTempFile("biblioteka-loans-", ".db")
        try {
            val r = repo(file)
            r.saveBook(book())
            r.lendCopy("book-one", "copy-one", "Anna", currentTimeMillis() + 1_000_000L, "Na weekend")
            val active = r.books.value.single()
            val loan = active.activeLoans.single()
            assertTrue(active.copies.single { it.id == "copy-one" }.lentOut)
            assertEquals("Anna", loan.borrower)
            assertFailsWith<IllegalArgumentException> {
                r.lendCopy("book-one", "copy-one", "Piotr", null, "")
            }
            assertFailsWith<IllegalArgumentException> { r.deleteEdition("book-one", "edition-one") }
            assertFailsWith<IllegalArgumentException> { r.deleteBook("book-one") }
            assertFailsWith<IllegalArgumentException> { r.deleteCopy("book-one", "copy-one") }
            r.returnLoan("book-one", loan.id)
            assertFalse(r.books.value.single().copies.single { it.id == "copy-one" }.lentOut)
            assertTrue(r.books.value.single().activeLoans.isEmpty())
            assertNotNull(r.books.value.single().loans.single().returnedAtMillis)
            r.lendCopy("book-one", "copy-one", "Piotr", null, "")
            r.close()

            val reopened = repo(file)
            val data = reopened.books.value.single()
            assertEquals(2, data.loans.size)
            assertEquals(1, data.activeLoans.size)
            assertEquals("Piotr", data.activeLoans.single().borrower)
            reopened.returnLoan("book-one", data.activeLoans.single().id)
            assertTrue(reopened.books.value.single().activeLoans.isEmpty())
            reopened.deleteBook("book-one")
            assertTrue(reopened.books.value.isEmpty())
            reopened.close()
        } finally {
            file.delete()
        }
    }

    @Test
    fun migrationFromV2RetainsBooksAndTracking() {
        val file = File.createTempFile("biblioteka-loan-migrate-", ".db")
        try {
            Class.forName("org.sqlite.JDBC")
            DriverManager.getConnection("jdbc:sqlite:" + file.absolutePath).use { db ->
                db.createStatement().use { st ->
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
                    st.executeUpdate(
                        "CREATE TABLE book_tracking (book_id TEXT NOT NULL PRIMARY KEY, " +
                            "is_wishlisted INTEGER NOT NULL DEFAULT 0, " +
                            "reading_status TEXT NOT NULL DEFAULT 'UNREAD', " +
                            "current_page INTEGER NOT NULL DEFAULT 0, " +
                            "total_pages INTEGER NOT NULL DEFAULT 0, " +
                            "rating INTEGER NOT NULL DEFAULT 0, " +
                            "updated_at INTEGER NOT NULL DEFAULT 0)"
                    )
                    st.executeUpdate("INSERT INTO books(id, title) VALUES ('oldbook', 'Zapisana książka')")
                    st.executeUpdate("PRAGMA user_version = 2")
                }
            }
            val r = repo(file)
            assertEquals("Zapisana książka", r.books.value.single().title)
            assertTrue(r.books.value.single().loans.isEmpty())
            r.close()
        } finally {
            file.delete()
        }
    }
}
