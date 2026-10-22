package org.example.project.core.backup

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.database.SqlDelightLibraryRepository
import org.example.project.core.media.readLibraryImage
import org.example.project.core.media.saveSyncedLibraryImage
import org.example.project.core.model.*
import org.example.project.db.LibraryDatabase
import org.example.project.core.sync.SyncSnapshot
import java.io.File
import java.util.Properties
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LibraryBackupTest {
    private fun repo(file: File) = SqlDelightLibraryRepository(
        JdbcSqliteDriver("jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema)
    )
    @Test
    fun backupPreservesBooksLoansReadingStateAndLocalCovers() = runBlocking {
        val fileA = File.createTempFile("biblioteka-backup-a-", ".db")
        val fileB = File.createTempFile("biblioteka-backup-b-", ".db")
        val ref = "cover:" + UUID.randomUUID()
        val image = ByteArray(18001) { (it % 251).toByte() }
        try {
            val original = repo(fileA)
            val restored = repo(fileB)
            saveSyncedLibraryImage(ref, image)
            original.saveBook(
                LibraryBook(
                    id = "book-test",
                    title = "Wspomnienia",
                    authors = listOf("Autor"),
                    editions = listOf(BookEdition(id = "edition-a", coverUrl = ref)),
                    copies = listOf(BookCopy(id = "copy-a", editionId = "edition-a")),
                    primaryEditionId = "edition-a",
                    tracking = BookTracking(readingStatus = ReadingStatus.READING,
                        currentPage = 34, totalPages = 150),
                )
            )
            original.lendCopy("book-test", "copy-a", "Czytelnik", null, "Notatka")
            original.addCollection("Fantasy", "Moje tomy")
            val archive = createLibraryBackupZip(original.exportSyncSnapshot())
            val decoded = readLibraryBackupZip(archive)
            assertEquals(1, decoded.snapshot.books.size)
            assertEquals(1, decoded.images.size)
            assertContentEquals(image, decoded.images.getValue(ref))
            val result = importLibraryBackup(restored, decoded)
            assertEquals(1, result.imported.importedBooks)
            assertEquals(1, result.imagesRestored)
            assertEquals("Wspomnienia", restored.books.value.single().title)
            assertEquals(34, restored.books.value.single().tracking.currentPage)
            assertEquals(1, restored.books.value.single().activeLoans.size)
            assertContentEquals(image, readLibraryImage(ref)!!)
            val again = importLibraryBackup(restored, decoded)
            assertEquals(0, again.imported.importedBooks)
            original.close()
            restored.close()
        } finally {
            fileA.delete()
            fileB.delete()
            val localAppData = System.getenv("LOCALAPPDATA")
            val coverDir = if (localAppData.isNullOrBlank()) {
                File(System.getProperty("user.home"), ".biblioteka/covers")
            } else File(localAppData, "Biblioteka/covers")
            File(coverDir, ref.removePrefix("cover:") + ".img").delete()
        }
    }

    @Test
    fun rejectsUnknownFilesAndPathTraversal() = runBlocking {
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("biblioteka-v1.json"))
            zip.write(org.example.project.core.sync.encodeSyncSnapshot(
                SyncSnapshot(emptyList(), emptyList())).encodeToByteArray())
            zip.closeEntry()
            zip.putNextEntry(java.util.zip.ZipEntry("../secrets.txt"))
            zip.write("bad".encodeToByteArray())
            zip.closeEntry()
        }
        assertFailsWith<IllegalArgumentException> { readLibraryBackupZip(out.toByteArray()) }
        assertTrue(!isLibraryBackupImageRef("cover:../../private"))
    }
}
