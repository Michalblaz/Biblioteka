package org.example.project.core.sync

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.database.SqlDelightLibraryRepository
import org.example.project.core.model.*
import org.example.project.db.LibraryDatabase
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class LanDeletionConflictTest {
    private fun open(file: File) = SqlDelightLibraryRepository(
        JdbcSqliteDriver("jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema)
    )
    private fun book(title: String = "Książka") = LibraryBook(
        id = "shared",
        title = title,
        authors = listOf("Autor"),
        editions = listOf(BookEdition("edition")),
        copies = listOf(BookCopy("copy", "edition")),
        primaryEditionId = "edition",
    )
    private suspend fun setTitle(repo: SqlDelightLibraryRepository, title: String) {
        repo.updateBookWithPrimaryEdition(
            "shared", BookFormData(title = title, author = "Autor")
        )
    }

    @Test
    fun deletionPropagatesWithoutResurrectionAndSurvivesRestart() = runBlocking {
        val f1 = File.createTempFile("book-delete-a-", ".db")
        val f2 = File.createTempFile("book-delete-b-", ".db")
        try {
            val a = open(f1)
            val b = open(f2)
            a.saveBook(book())
            b.importMissingFromLan(a.exportSyncSnapshot())
            a.importMissingFromLan(b.exportSyncSnapshot())
            a.deleteBook("shared")
            val result = b.importMissingFromLan(a.exportSyncSnapshot())
            assertEquals(1, result.deletedBooks)
            assertTrue(b.books.value.isEmpty())
            assertTrue(b.exportSyncSnapshot().deletions.any { it.bookId == "shared" })
            a.importMissingFromLan(b.exportSyncSnapshot())
            assertTrue(a.books.value.isEmpty())
            a.close()
            b.close()

            val reopened = open(f2)
            val stale = reopened.importMissingFromLan(
                SyncSnapshot(listOf(book()), emptyList())
            )
            assertEquals(0, stale.importedBooks)
            assertTrue(reopened.books.value.isEmpty())
            reopened.close()
        } finally {
            f1.delete()
            f2.delete()
        }
    }

    @Test
    fun deletionAgainstEditedBookBecomesExplicitConflict() = runBlocking {
        val localFile = File.createTempFile("book-delete-conflict-", ".db")
        try {
            val local = open(localFile)
            local.saveBook(book())
            local.importMissingFromLan(SyncSnapshot(listOf(book()), emptyList()))
            setTitle(local, "Edytowana lokalnie")
            val marker = SyncDeletion(
                "shared", bookSyncFingerprint(book()), 123L,
            )
            val result = local.importMissingFromLan(
                SyncSnapshot(emptyList(), emptyList(), listOf(marker))
            )
            assertEquals(0, result.deletedBooks)
            assertEquals("Edytowana lokalnie", local.books.value.single().title)
            assertTrue(local.syncConflicts.value.single().remoteDeleted)
            local.close()
            val reopened = open(localFile)
            assertEquals(1, reopened.syncConflicts.value.size)
            reopened.resolveSyncConflict("shared", SyncConflictChoice.USE_REMOTE)
            assertTrue(reopened.books.value.isEmpty())
            assertTrue(reopened.exportSyncSnapshot().deletions.isNotEmpty())
            reopened.close()
        } finally { localFile.delete() }
    }

    @Test
    fun keepLocalPropagatesOnlyIfRemoteHasNotChangedAgain() = runBlocking {
        val fa = File.createTempFile("book-choose-a-", ".db")
        val fb = File.createTempFile("book-choose-b-", ".db")
        try {
            val a = open(fa)
            val b = open(fb)
            a.saveBook(book())
            b.importMissingFromLan(a.exportSyncSnapshot())
            a.importMissingFromLan(b.exportSyncSnapshot())
            setTitle(a, "Wersja A")
            setTitle(b, "Wersja B")
            val conflicted = a.importMissingFromLan(b.exportSyncSnapshot())
            assertEquals(1, conflicted.conflictingTitles.size)
            assertEquals(1, a.syncConflicts.value.size)
            a.resolveSyncConflict("shared", SyncConflictChoice.KEEP_LOCAL)
            val pending = a.exportSyncSnapshot()
            assertEquals(1, pending.resolutions.size)
            setTitle(b, "Wersja B jeszcze zmieniona")
            val rejected = b.importMissingFromLan(pending)
            assertTrue(rejected.acceptedResolutions.isEmpty())
            assertEquals("Wersja B jeszcze zmieniona", b.books.value.single().title)
            a.close()
            b.close()
        } finally { fa.delete(); fb.delete() }
    }

    @Test
    fun keepLocalConditionalOverrideIsAcceptedWhenRemoteStillMatches() = runBlocking {
        val fa = File.createTempFile("book-approve-a-", ".db")
        val fb = File.createTempFile("book-approve-b-", ".db")
        try {
            val a = open(fa)
            val b = open(fb)
            a.saveBook(book())
            b.importMissingFromLan(a.exportSyncSnapshot())
            a.importMissingFromLan(b.exportSyncSnapshot())
            setTitle(a, "Wygrywa A")
            setTitle(b, "Przegrywa B")
            a.importMissingFromLan(b.exportSyncSnapshot())
            a.resolveSyncConflict("shared", SyncConflictChoice.KEEP_LOCAL)
            val accepted = b.importMissingFromLan(a.exportSyncSnapshot())
            assertEquals(listOf("shared"), accepted.acceptedResolutions)
            assertEquals("Wygrywa A", b.books.value.single().title)
            a.importMissingFromLan(b.exportSyncSnapshot())
            assertTrue(a.exportSyncSnapshot().resolutions.isEmpty())
            assertEquals("Wygrywa A", a.books.value.single().title)
            a.close()
            b.close()
        } finally { fa.delete(); fb.delete() }
    }

    @Test
    fun deletionDoesNotRemoveActiveLoan() = runBlocking {
        val file = File.createTempFile("book-loan-delete-", ".db")
        try {
            val r = open(file)
            r.saveBook(book())
            r.lendCopy("shared", "copy", "Czytelnik", null, "")
            assertFailsWith<IllegalArgumentException> { r.deleteBook("shared") }
            val attempted = r.importMissingFromLan(
                SyncSnapshot(emptyList(), emptyList(),
                    listOf(SyncDeletion("shared", bookSyncFingerprint(book()), 124L)))
            )
            assertEquals(0, attempted.deletedBooks)
            assertEquals(1, attempted.conflictingTitles.size)
            assertTrue(r.books.value.single().activeLoans.isNotEmpty())
            r.close()
        } finally { file.delete() }
    }
    @Test
    fun keepLocalDeletionRequiresConfirmationAndDoesNotReappear() = runBlocking {
        val fa = File.createTempFile("delete-confirm-a-", ".db")
        val fb = File.createTempFile("delete-confirm-b-", ".db")
        try {
            val a = open(fa)
            val b = open(fb)
            a.saveBook(book())
            b.importMissingFromLan(a.exportSyncSnapshot())
            a.importMissingFromLan(b.exportSyncSnapshot())
            a.deleteBook("shared")
            setTitle(b, "Zmieniona po usunięciu")
            val conflicted = a.importMissingFromLan(b.exportSyncSnapshot())
            assertEquals(1, conflicted.conflictingTitles.size)
            assertTrue(a.syncConflicts.value.single().localDeleted)
            a.resolveSyncConflict("shared", SyncConflictChoice.KEEP_LOCAL)
            assertEquals(1, a.exportSyncSnapshot().resolutions.size)

            val accepted = b.importMissingFromLan(a.exportSyncSnapshot())
            assertEquals(listOf("shared"), accepted.acceptedResolutions)
            assertTrue(b.books.value.isEmpty())
            a.importMissingFromLan(b.exportSyncSnapshot())
            assertTrue(a.exportSyncSnapshot().resolutions.isEmpty())
            assertTrue(a.books.value.isEmpty())
            a.close()
            b.close()
        } finally { fa.delete(); fb.delete() }
    }

    @Test
    fun choosingRemoteEditionAppliesStoredCandidate() = runBlocking {
        val file = File.createTempFile("remote-choice-", ".db")
        try {
            val r = open(file)
            r.saveBook(book("Moja książka"))
            val result = r.importMissingFromLan(
                SyncSnapshot(listOf(book("Zdalna książka")), emptyList())
            )
            assertEquals(1, result.conflictingTitles.size)
            r.resolveSyncConflict("shared", SyncConflictChoice.USE_REMOTE)
            assertEquals("Zdalna książka", r.books.value.single().title)
            assertTrue(r.syncConflicts.value.isEmpty())
            r.close()
        } finally { file.delete() }
    }

    @Test
    fun fingerprintMaintainsHistoricalVersionOneHash() {
        val book = book()
        val payloadV2 = encodeSyncSnapshot(SyncSnapshot(listOf(book), emptyList()))
        val payloadV1 = payloadV2.replaceFirst(
            "\"version\":2,\"deletions\":[],\"resolutions\":[],",
            "\"version\":1,",
        )
        assertTrue(payloadV1 != payloadV2)
        assertEquals(stableSyncHash(payloadV1), bookSyncFingerprint(book))
    }

}
