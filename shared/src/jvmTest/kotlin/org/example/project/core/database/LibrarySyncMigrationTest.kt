package org.example.project.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.db.LibraryDatabase
import java.io.File
import java.sql.DriverManager
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibrarySyncMigrationTest {
    @Test
    fun versionFiveLibraryMigratesWithoutDroppingBooksOrOldBaselines() = runBlocking {
        val file = File.createTempFile("biblioteka-m5-to-m6-", ".db")
        try {
            Class.forName("org.sqlite.JDBC")
            DriverManager.getConnection("jdbc:sqlite:" + file.absolutePath).use { connection ->
                connection.createStatement().use { statement ->
                    listOf(
                        "CREATE TABLE books (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL," +
                            " description TEXT NOT NULL DEFAULT '', series_name TEXT," +
                            " series_order INTEGER, primary_edition_id TEXT," +
                            " updated_at INTEGER NOT NULL DEFAULT 0)",
                        "CREATE TABLE book_authors (book_id TEXT NOT NULL, sort_order INTEGER NOT NULL," +
                            " author_name TEXT NOT NULL, PRIMARY KEY(book_id,sort_order))",
                        "CREATE TABLE editions (id TEXT NOT NULL PRIMARY KEY, book_id TEXT NOT NULL," +
                            " isbn13 TEXT, publisher TEXT, publication_year INTEGER," +
                            " binding TEXT NOT NULL, cover_url TEXT, placeholder_style TEXT NOT NULL)",
                        "CREATE TABLE copies (id TEXT NOT NULL PRIMARY KEY, edition_id TEXT NOT NULL," +
                            " ownership TEXT NOT NULL, location TEXT, lent_out INTEGER NOT NULL DEFAULT 0)",
                        "CREATE TABLE book_tracking (book_id TEXT NOT NULL PRIMARY KEY," +
                            " is_wishlisted INTEGER NOT NULL DEFAULT 0," +
                            " reading_status TEXT NOT NULL DEFAULT 'UNREAD'," +
                            " current_page INTEGER NOT NULL DEFAULT 0," +
                            " total_pages INTEGER NOT NULL DEFAULT 0," +
                            " rating INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL DEFAULT 0)",
                        "CREATE TABLE loans (id TEXT NOT NULL PRIMARY KEY, copy_id TEXT NOT NULL," +
                            " borrower TEXT NOT NULL, lent_at INTEGER NOT NULL, due_at INTEGER," +
                            " returned_at INTEGER, note TEXT NOT NULL DEFAULT '')",
                        "CREATE TABLE collections (id TEXT NOT NULL PRIMARY KEY," +
                            " name TEXT NOT NULL COLLATE NOCASE UNIQUE," +
                            " description TEXT NOT NULL DEFAULT '', created_at INTEGER NOT NULL)",
                        "CREATE TABLE collection_books (collection_id TEXT NOT NULL," +
                            " book_id TEXT NOT NULL, PRIMARY KEY(collection_id,book_id))",
                        "CREATE TABLE sync_book_baselines (book_id TEXT NOT NULL PRIMARY KEY," +
                            " content_hash TEXT NOT NULL)"
                    ).forEach(statement::executeUpdate)
                    statement.executeUpdate(
                        "INSERT INTO books(id,title,series_name,series_order) " +
                        "VALUES('old','Książka sprzed aktualizacji','Seria',2)"
                    )
                    statement.executeUpdate(
                        "INSERT INTO sync_book_baselines(book_id,content_hash) " +
                        "VALUES('old','historical-content-hash')"
                    )
                    statement.executeUpdate("PRAGMA user_version = 5")
                }
            }
            val repo = SqlDelightLibraryRepository(
                JdbcSqliteDriver(
                    "jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema
                )
            )
            assertEquals(1, repo.books.value.size)
            assertEquals("Książka sprzed aktualizacji", repo.books.value.single().title)
            assertEquals(2, repo.books.value.single().seriesOrder)
            assertTrue(repo.syncConflicts.value.isEmpty())
            assertTrue(repo.exportSyncSnapshot().deletions.isEmpty())
            repo.deleteBook("old")
            assertEquals(1, repo.exportSyncSnapshot().deletions.size)
            repo.close()

            val reopened = SqlDelightLibraryRepository(
                JdbcSqliteDriver(
                    "jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema
                )
            )
            assertTrue(reopened.books.value.isEmpty())
            assertEquals("old", reopened.exportSyncSnapshot().deletions.single().bookId)
            reopened.close()
        } finally {
            file.delete()
        }
    }
}
