package org.example.project.core.sync

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.database.SqlDelightLibraryRepository
import org.example.project.core.model.LibraryBook
import org.example.project.db.LibraryDatabase
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.test.assertNotEquals

class LanPersistentPairingTest {
    private fun db(file: File) = SqlDelightLibraryRepository(
        JdbcSqliteDriver("jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema)
    )

    private fun dataDir(name: String) =
        kotlin.io.path.createTempDirectory(name).toFile()

    @Test
    fun credentialsSerializationRejectsMalformedData() {
        val valid = TrustedLanState(
            hostId = newLanSecret(),
            peers = listOf(
                TrustedLanPeer(newLanSecret(), newLanSecret(), "Telefon",
                    "192.168.0.8", newLanSecret(), false)
            ),
        )
        assertEquals(valid, decodeTrustedLanState(encodeTrustedLanState(valid)))
        assertFailsWith<IllegalArgumentException> {
            decodeTrustedLanState(
                encodeTrustedLanState(valid.copy(
                    peers = valid.peers.map { it.copy(secret = "bad") }
                ))
            )
        }
    }

    @Test
    fun discoverHostIdentifierNeverBroadcastsSecret() {
        val hostId = newLanSecret()
        val candidate = decodeLanDiscoveryHost(
            "192.168.1.10", LAN_DISCOVERY_REPLY + "|Biblioteka PC|" + hostId,
        )
        assertEquals(hostId, candidate?.hostId)
        assertEquals("Biblioteka PC", candidate?.name)
        assertEquals(null, decodeLanDiscoveryHost(
            "8.8.8.8", LAN_DISCOVERY_REPLY + "|fake|" + hostId
        ))
    }

    @Test
    fun pairedPhoneReconnectsAfterWindowsRestartWithoutQrAndRevocationWorks() = runBlocking {
        val dir = dataDir("biblioteka-pairing-")
        val old = System.getProperty("biblioteka.lan.pairing.dir")
        System.setProperty("biblioteka.lan.pairing.dir", dir.absolutePath)
        val dbFile = File.createTempFile("biblioteka-persistent-lan-", ".db")
        val repository = db(dbFile)
        var first: LocalLanServer? = null
        var second: LocalLanServer? = null
        try {
            repository.saveBook(LibraryBook(id = "book", title = "Biblioteka", authors = listOf("Autor")))
            first = createLanServer(repository) ?: error("Desktop LAN unavailable")
            first.start()
            val originalCode = first.secret
            val trustedPhone = pairLanComputer("127.0.0.1", originalCode, "Telefon testowy")
            assertEquals(1, knownLanPeers(true).size)
            assertEquals(1, knownLanPeers(false).size)
            assertTrue(isLanSecret(trustedPhone.secret))
            assertNotEquals(originalCode, trustedPhone.secret)
            val initial = requestLanExchange(
                "127.0.0.1", trustedPhone.secret,
                encodeSyncSnapshot(repository.exportSyncSnapshot()), trustedPhone.id
            )
            assertEquals(1, decodeSyncReply(initial).snapshot.books.size)

            first.stop()
            first = null
            second = createLanServer(repository) ?: error("Cannot restart LAN host")
            assertNotEquals(originalCode, second.secret)
            second.start()
            val response = requestLanExchange(
                "127.0.0.1", trustedPhone.secret,
                encodeSyncSnapshot(repository.exportSyncSnapshot()), trustedPhone.id
            )
            assertEquals(1, decodeSyncReply(response).snapshot.books.size)

            val forged = newLanSecret()
            assertFailsWith<Exception> {
                requestLanExchange("127.0.0.1", forged,
                    encodeSyncSnapshot(repository.exportSyncSnapshot()), trustedPhone.id)
            }
            val state = loadTrustedLanState()
            saveTrustedLanState(state.copy(
                peers = state.peers.filterNot { it.isHostSide && it.id == trustedPhone.id }
            ))
            assertTrue(knownLanPeers(false).any { it.id == trustedPhone.id })
            assertFailsWith<Exception> {
                requestLanExchange("127.0.0.1", trustedPhone.secret,
                    encodeSyncSnapshot(repository.exportSyncSnapshot()), trustedPhone.id)
            }
            // Old/one-time QR authorization remains available when a new host
            // dialog is explicitly opened, to recover from lost pairings.
            val once = requestLanExchange(
                "127.0.0.1", second.secret,
                encodeSyncSnapshot(repository.exportSyncSnapshot())
            )
            assertEquals(1, decodeSyncReply(once).snapshot.books.size)
        } finally {
            first?.stop()
            second?.stop()
            repository.close()
            dbFile.delete()
            if (old == null) System.clearProperty("biblioteka.lan.pairing.dir")
            else System.setProperty("biblioteka.lan.pairing.dir", old)
            dir.deleteRecursively()
        }
    }

    @Test
    fun pairCodeCannotBeReplayedAfterRevocationInSameSession() = runBlocking {
        val dir = dataDir("biblioteka-replay-")
        val old = System.getProperty("biblioteka.lan.pairing.dir")
        System.setProperty("biblioteka.lan.pairing.dir", dir.absolutePath)
        val file = File.createTempFile("biblioteka-replaydb-", ".db")
        val repo = db(file)
        val server = createLanServer(repo) ?: error("Server unavailable")
        try {
            server.start()
            val req = LanPairRequest(newLanSecret(), "Test", newLanSecret())
            val encoded = encodeLanPairRequest(req)
            decodeLanPairAcknowledgement(sendLanPairRequest(
                "127.0.0.1", server.secret, encoded
            ))
            forgetLanPeer(req.id)
            assertFailsWith<Exception> {
                sendLanPairRequest("127.0.0.1", server.secret, encoded)
            }
            Unit
        } finally {
            server.stop()
            repo.close()
            file.delete()
            if (old == null) System.clearProperty("biblioteka.lan.pairing.dir")
            else System.setProperty("biblioteka.lan.pairing.dir", old)
            dir.deleteRecursively()
        }
    }
}
