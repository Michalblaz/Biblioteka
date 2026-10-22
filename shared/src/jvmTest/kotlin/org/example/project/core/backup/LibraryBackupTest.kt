package org.example.project.core.backup

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.database.SqlDelightLibraryRepository
import org.example.project.core.media.readLibraryImage
import org.example.project.core.media.saveSyncedLibraryImage
import org.example.project.core.model.*
import org.example.project.db.LibraryDatabase
import java.io.File
import java.util.Properties
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LibraryBackupTest {
    private fun db(file: File) = SqlDelightLibraryRepository(
        JdbcSqliteDriver("jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema)
    )

    private fun sample(ref: String) = LibraryBook(
        id = "book-from-backup", title = "Książka odzyskana",
        authors = listOf("Autorka PL"), description = "Opis",
        seriesName = "Trylogia", seriesOrder = 2,
        editions = listOf(BookEdition(id = "edition-from-backup", isbn13 = "9788324076543",
            publisher = "Polskie wydawnictwo", coverUrl = ref)),
        copies = listOf(BookCopy(id = "copy-from-backup", editionId = "edition-from-backup")),
        primaryEditionId = "edition-from-backup",
    )

    @Test
    fun exportZipAndRecoverIntoEmptyDatabaseIncludingCoversAndLoans() = runBlocking {
        val first = File.createTempFile("bib-export-", ".db")
        val second = File.createTempFile("bib-restore-", ".db")
        val ref = "cover:" + UUID.randomUUID()
        val bytes = ByteArray(15_321) { (it % 251).toByte() }
        val root = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotEmpty() }
            ?.let { File(it, "Biblioteka/covers") }
            ?: File(System.getProperty("user.home"), ".biblioteka/covers")
        try {
            saveSyncedLibraryImage(ref, bytes)
            val origin = db(first)
            origin.addCollection("Przeczytane", "Półka ze wspomnieniami")
            origin.saveBook(sample(ref))
            origin.setBookCollections("book-from-backup",
                setOf(origin.collections.value.single().id))
            origin.lendCopy("book-from-backup", "copy-from-backup",
                "Jan", null, "Wypożyczono wczoraj")
            val zip = createLibraryBackup(origin)
            assertTrue(zip.size > 100)
            // Emulate complete loss of the original local cover directory.
            File(root, ref.removePrefix("cover:") + ".img").delete()
            val receiver = db(second)
            val outcome = restoreLibraryBackup(receiver, zip)
            assertEquals(1, outcome.newBooks)
            assertEquals(1, outcome.newCollections)
            assertEquals(1, outcome.importedImages)
            assertEquals(1, receiver.books.value.size)
            assertEquals("Trylogia", receiver.books.value.single().seriesName)
            assertEquals("Jan", receiver.books.value.single().loans.single().borrower)
            assertEquals(1, receiver.books.value.single().collectionIds.size)
            assertEquals("Przeczytane", receiver.collections.value.single().name)
            assertTrue(bytes.contentEquals(readLibraryImage(ref)))
            val again = restoreLibraryBackup(receiver, zip)
            assertEquals(0, again.newBooks)
            origin.close()
            receiver.close()
        } finally {
            first.delete(); second.delete()
            File(root, ref.removePrefix("cover:") + ".img").delete()
        }
        Unit
    }

    @Test
    fun malformedArchiveCannotWriteIntoLibrary() = runBlocking {
        val file = File.createTempFile("bib-malicious-", ".db")
        val receiver = db(file)
        try {
            val pathTraversal = zipBackupEntries(mapOf(
                "manifest.json" to """{"format":"BibliotekaBackup","version":1,
                    "books":0,"collections":0,"images":0,"parts":0}""".encodeToByteArray(),
                "catalog/collections.json" to "invalid".encodeToByteArray(),
                "evil-file.txt" to "payload".encodeToByteArray(),
            ))
            assertFailsWith<IllegalArgumentException> {
                restoreLibraryBackup(receiver, pathTraversal)
            }
            assertTrue(receiver.books.value.isEmpty())
            assertFailsWith<IllegalArgumentException> {
                zipBackupEntries(mapOf("../out.txt" to "danger".encodeToByteArray()))
            }
        } finally { receiver.close(); file.delete() }
        Unit
    }

    @Test
    fun conflictingExistingBookIsNotSilentlyReplaced() = runBlocking {
        val source = File.createTempFile("bib-src-", ".db")
        val destination = File.createTempFile("bib-local-", ".db")
        try {
            val a = db(source)
            val b = db(destination)
            a.saveBook(sample("https://covers.openlibrary.org/b/id/123-L.jpg"))
            b.saveBook(sample("https://covers.openlibrary.org/b/id/123-L.jpg")
                .copy(title = "Inna lokalna wersja"))
            val result = restoreLibraryBackup(b, createLibraryBackup(a))
            assertEquals(0, result.newBooks)
            assertEquals(1, result.conflicts)
            assertEquals("Inna lokalna wersja", b.books.value.single().title)
            a.close(); b.close()
        } finally { source.delete(); destination.delete() }
        Unit
    }
}
