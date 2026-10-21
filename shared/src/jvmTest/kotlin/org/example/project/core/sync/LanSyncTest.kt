package org.example.project.core.sync

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.database.SqlDelightLibraryRepository
import org.example.project.core.model.*
import org.example.project.db.LibraryDatabase
import java.io.File
import java.util.Properties
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LanSyncTest {
    private fun open(db: File) = SqlDelightLibraryRepository(
        JdbcSqliteDriver("jdbc:sqlite:" + db.absolutePath, Properties(), LibraryDatabase.Schema)
    )

    private fun book(id: String, title: String): LibraryBook = LibraryBook(
        id = id,
        title = title,
        authors = listOf("Test Author"),
        editions = listOf(BookEdition(id = "ed-" + id, publisher = "Publisher")),
        copies = listOf(BookCopy(id = "copy-" + id, editionId = "ed-" + id)),
        primaryEditionId = "ed-" + id,
        seriesName = "Test Series",
        seriesOrder = 2,
        tracking = BookTracking(readingStatus = ReadingStatus.READING, currentPage = 17,
            totalPages = 100, rating = 4),
    )

    @Test
    fun pairingQrRoundTripAndInputValidation() {
        val secret = newLanSecret()
        val value = createLanPairingCode("192.168.0.15", secret)
        assertEquals(LanPairingData("192.168.0.15", secret), parseLanPairingCode(value))
        assertEquals(null, parseLanPairingCode("https://example.org/"))
        assertEquals(null, parseLanPairingCode("biblioteka-lan:v1:8.8.8.8:" + secret))
        assertEquals(null, parseLanPairingCode("biblioteka-lan:v1:192.168.1.2:1234"))
        assertFailsWith<IllegalArgumentException> {
            createLanPairingCode("1.1.1.1", secret)
        }
    }

    @Test
    fun desktopHostRespondsToLocalDiscoveryButDoesNotRevealSecret() {
        val db = File.createTempFile("biblioteka-discovery-", ".db")
        val repo = open(db)
        val server = createLanServer(repo) ?: error("Desktop server not supported")
        try {
            server.start()
            DatagramSocket().use { socket ->
                socket.soTimeout = 600
                val bytes = LAN_DISCOVERY_REQUEST.encodeToByteArray()
                val endpoint = InetAddress.getByName("127.0.0.1")
                var received: String? = null
                repeat(5) {
                    socket.send(DatagramPacket(bytes, bytes.size, endpoint, LAN_DISCOVERY_PORT))
                    val incoming = DatagramPacket(ByteArray(256), 256)
                    try {
                        socket.receive(incoming)
                        received = String(incoming.data, incoming.offset, incoming.length)
                    } catch (_: java.net.SocketTimeoutException) {}
                    if (received != null) return@repeat
                }
                assertTrue(received?.startsWith(LAN_DISCOVERY_REPLY + "|") == true)
                assertFalse(received.orEmpty().contains(server.secret))
            }
        } finally {
            server.stop()
            repo.close()
            db.delete()
        }
    }

    @Test
    fun serializationRoundtripAndIpv4Restrictions() {
        val source = SyncSnapshot(
            books = listOf(book("one", "Title One")),
            collections = listOf(BookCollection("shelf1", "Fantasy")),
        )
        assertEquals(source, decodeSyncSnapshot(encodeSyncSnapshot(source)))
        assertTrue(isPrivateLanAddress("192.168.1.5"))
        assertTrue(isPrivateLanAddress("10.3.2.1"))
        assertTrue(isPrivateLanAddress("172.20.5.3"))
        assertFalse(isPrivateLanAddress("8.8.8.8"))
        assertFalse(isPrivateLanAddress("192.168.1.256"))
        assertFalse(isPrivateLanAddress("malicious.example.org"))
        assertFailsWith<IllegalArgumentException> {
            decodeSyncSnapshot("""{"version":99,"books":[],"collections":[]}""")
        }
    }

    @Test
    fun encryptedPayloadCannotBeReadWithAnotherCode() {
        val key = newLanSecret()
        val content = """{"title":"Private books"}"""
        val ciphertext = encryptLanPayload(content, key)
        assertFalse(ciphertext.contains("Private books"))
        assertEquals(content, decryptLanPayload(ciphertext, key))
        assertFailsWith<Exception> { decryptLanPayload(ciphertext, newLanSecret()) }
    }

    @Test
    fun additiveMergeNeverOverwritesExistingBooks() = runBlocking {
        val temp = File.createTempFile("biblioteka-lan-", ".db")
        try {
            val repo = open(temp)
            repo.addCollection("Personal", "")
            repo.saveBook(book("same", "Local title"))
            val incoming = SyncSnapshot(
                books = listOf(book("same", "Remote title"), book("other", "New remote book")),
                collections = listOf(BookCollection("shelf2", "Remote shelf")),
            )
            val result = repo.importMissingFromLan(incoming)
            assertEquals(1, result.importedBooks)
            assertEquals(1, result.skippedExistingBooks)
            assertEquals(1, result.importedCollections)
            assertEquals("Local title", repo.books.value.first { it.id == "same" }.title)
            assertEquals(2, repo.books.value.size)
            val idempotent = repo.importMissingFromLan(incoming)
            assertEquals(0, idempotent.importedBooks)
            assertEquals(0, idempotent.importedCollections)
            repo.close()
        } finally { temp.delete() }
    }

    @Test
    fun localhostEncryptedExchangeAddsNewBooksInBothDirections() = runBlocking {
        val first = File.createTempFile("biblioteka-lan-host-", ".db")
        val second = File.createTempFile("biblioteka-lan-client-", ".db")
        val host = open(first)
        val guest = open(second)
        val server = createLanServer(host) ?: error("Desktop server unavailable")
        try {
            host.saveBook(book("host", "Book on PC"))
            guest.saveBook(book("guest", "Book on phone"))
            server.start()
            val text = requestLanExchange(
                "127.0.0.1", server.secret,
                encodeSyncSnapshot(SyncSnapshot(guest.books.value, guest.collections.value))
            )
            val response = decodeSyncReply(text)
            assertEquals(1, response.serverImportedBooks)
            assertEquals(1, guest.importMissingFromLan(response.snapshot).importedBooks)
            assertEquals(2, host.books.value.size)
            assertEquals(2, guest.books.value.size)
        } finally {
            server.stop()
            host.close()
            guest.close()
            first.delete()
            second.delete()
        }
    }
}
