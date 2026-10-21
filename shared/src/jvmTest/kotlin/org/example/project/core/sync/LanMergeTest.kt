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

class LanMergeTest {
    private fun open(file: File) = SqlDelightLibraryRepository(
        JdbcSqliteDriver("jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema)
    )

    private fun example(title: String = "Wspólny tytuł") = LibraryBook(
        id = "book", title = title, authors = listOf("Author"),
        editions = listOf(BookEdition(id = "edition", publisher = "Publisher")),
        copies = listOf(BookCopy(id = "copy", editionId = "edition")),
        primaryEditionId = "edition",
    )

    @Test
    fun threeWayMergeUpdatesOnlyCleanCopyAndReportsConcurrentEdits() = runBlocking {
        val file = File.createTempFile("biblioteka-threeway-", ".db")
        try {
            val repo = open(file)
            repo.saveBook(example())
            // Agree on a common baseline. The initial call is allowed to do this
            // only when both sides have exactly the same contents.
            val agreed = repo.importMissingFromLan(
                SyncSnapshot(listOf(example()), emptyList())
            )
            assertTrue(agreed.conflictingTitles.isEmpty())

            val remoteUpdated = example("Zmieniono na telefonie")
            val applied = repo.importMissingFromLan(
                SyncSnapshot(listOf(remoteUpdated), emptyList())
            )
            assertEquals(1, applied.updatedBooks)
            assertEquals("Zmieniono na telefonie", repo.books.value.single().title)
            assertTrue(applied.conflictingTitles.isEmpty())

            repo.updateBookWithPrimaryEdition(
                "book",
                BookFormData(title = "Edycja na Windows", author = "Author"),
            )
            val conflict = repo.importMissingFromLan(
                SyncSnapshot(listOf(example("Inna edycja Android")), emptyList())
            )
            assertEquals(0, conflict.updatedBooks)
            assertEquals(listOf("Inna edycja Android"), conflict.conflictingTitles)
            assertEquals("Edycja na Windows", repo.books.value.single().title)

            // A remote device still at the agreed baseline cannot overwrite
            // the local edit; instead the local edit is offered in the reply.
            val unchanged = repo.importMissingFromLan(
                SyncSnapshot(listOf(remoteUpdated), emptyList())
            )
            assertEquals(0, unchanged.updatedBooks)
            assertTrue(unchanged.conflictingTitles.isEmpty())
            assertEquals("Edycja na Windows", repo.books.value.single().title)
            repo.close()
        } finally { file.delete() }
    }

    @Test
    fun unknownDivergentCopyIsNeverSilentlyOverwritten() = runBlocking {
        val file = File.createTempFile("biblioteka-firstconflict-", ".db")
        try {
            val repo = open(file)
            repo.saveBook(example("Wersja lokalna"))
            val result = repo.importMissingFromLan(
                SyncSnapshot(listOf(example("Wersja obca")), emptyList())
            )
            assertEquals(0, result.updatedBooks)
            assertEquals(1, result.conflictingTitles.size)
            assertEquals("Wersja lokalna", repo.books.value.single().title)
            repo.close()
        } finally { file.delete() }
    }

    @Test
    fun coverMediaProtocolRoundtripWithEightMbLimit() {
        val ref = "cover:01403287-2a11-43bc-a22f-123456789abc"
        val data = ByteArray(17_031) { (it % 251).toByte() }
        val request = encodeLanMediaPacket(LanMediaPacket("put", ref, data))
        val parsed = decodeLanMediaPacket(request)
        assertEquals("put", parsed.action)
        assertEquals(ref, parsed.reference)
        assertTrue(data.contentEquals(parsed.bytes))
        assertFailsWith<IllegalArgumentException> {
            encodeLanMediaPacket(LanMediaPacket("put", "../unsafe", data))
        }
        assertFailsWith<IllegalArgumentException> {
            encodeLanMediaPacket(LanMediaPacket("put", ref, ByteArray(LAN_COVER_LIMIT + 1)))
        }
    }

    @Test
    fun baselinePersistsAcrossDatabaseReopen() = runBlocking {
        val file = File.createTempFile("biblioteka-syncbaseline-", ".db")
        try {
            val repo = open(file)
            repo.saveBook(example())
            repo.importMissingFromLan(SyncSnapshot(listOf(example()), emptyList()))
            repo.close()
            val next = open(file)
            val result = next.importMissingFromLan(
                SyncSnapshot(listOf(example("Tytuł z telefonu")), emptyList())
            )
            assertEquals(1, result.updatedBooks)
            assertEquals("Tytuł z telefonu", next.books.value.single().title)
            next.close()
        } finally { file.delete() }
    }
    @Test
    fun encryptedMediaEndpointTransfersImagesByUuid() = runBlocking {
        val file = File.createTempFile("biblioteka-media-", ".db")
        val originalRef = "cover:" + java.util.UUID.randomUUID().toString()
        val newRef = "cover:" + java.util.UUID.randomUUID().toString()
        val coverRoot = System.getenv("LOCALAPPDATA")
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it, "Biblioteka/covers") }
            ?: File(System.getProperty("user.home"), ".biblioteka/covers")
        val host = open(file)
        val service = createLanServer(host) ?: error("Missing desktop LAN host")
        val original = ByteArray(16_001) { (it % 237).toByte() }
        val incoming = ByteArray(25_001) { (it % 191).toByte() }
        try {
            org.example.project.core.media.saveSyncedLibraryImage(originalRef, original)
            host.saveBook(
                LibraryBook(
                    id = "media", title = "Cover book", authors = listOf("A"),
                    editions = listOf(BookEdition(id = "media-ed", coverUrl = originalRef)),
                    primaryEditionId = "media-ed",
                )
            )
            service.start()
            val getReply = decodeLanMediaPacket(
                requestLanMediaExchange(
                    "127.0.0.1", service.secret,
                    encodeLanMediaPacket(LanMediaPacket("get", originalRef))
                )
            )
            assertEquals("ok", getReply.action)
            assertTrue(original.contentEquals(getReply.bytes))

            host.updateEdition(
                "media",
                host.books.value.single().editions.single().copy(coverUrl = newRef),
            )
            val putReply = decodeLanMediaPacket(
                requestLanMediaExchange(
                    "127.0.0.1", service.secret,
                    encodeLanMediaPacket(LanMediaPacket("put", newRef, incoming))
                )
            )
            assertEquals("ok", putReply.action)
            assertTrue(incoming.contentEquals(
                org.example.project.core.media.readLibraryImage(newRef)
            ))
        } finally {
            service.stop()
            host.close()
            file.delete()
            File(coverRoot, originalRef.removePrefix("cover:") + ".img").delete()
            File(coverRoot, newRef.removePrefix("cover:") + ".img").delete()
        }
    }

}
