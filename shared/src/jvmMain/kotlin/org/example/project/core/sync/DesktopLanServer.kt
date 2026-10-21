package org.example.project.core.sync

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.example.project.core.database.LibraryRepository
import org.example.project.core.media.readLibraryImage
import org.example.project.core.media.saveSyncedLibraryImage
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.DatagramSocket
import java.net.DatagramPacket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.InetAddress
import java.util.concurrent.Executors
import java.util.concurrent.ExecutorService

actual fun createLanServer(repository: LibraryRepository): LocalLanServer? =
    DesktopLanServer(repository)

private class DesktopLanServer(private val repository: LibraryRepository) : LocalLanServer {
    override val secret: String = newLanSecret()
    private val hostId: String = getOrCreateLanHostId()
    private val seenPairRequests = mutableSetOf<String>()
    override val addresses: List<String> = buildList {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        while (interfaces != null && interfaces.hasMoreElements()) {
            val network = interfaces.nextElement()
            if (!network.isUp || network.isLoopback) continue
            val ips = network.inetAddresses
            while (ips.hasMoreElements()) {
                val addr = ips.nextElement()
                if (addr is Inet4Address && isPrivateLanAddress(addr.hostAddress)) {
                    add(addr.hostAddress)
                }
            }
        }
    }.distinct().sorted()

    private var server: HttpServer? = null
    private var workers: ExecutorService? = null
    private var discoverySocket: DatagramSocket? = null
    private var discoveryThread: Thread? = null

    @Synchronized
    override fun start() {
        if (server != null) return
        val created = HttpServer.create(InetSocketAddress("0.0.0.0", LAN_SYNC_PORT), 8)
        val pool = Executors.newFixedThreadPool(2) { task ->
            Thread(task, "biblioteka-lan-sync").apply { isDaemon = true }
        }
        created.executor = pool
        created.createContext("/sync") { exchange -> handle(exchange) }
        created.createContext("/media") { exchange -> handleMedia(exchange) }
        created.createContext("/pair") { exchange -> handlePair(exchange) }
        try {
            created.start()
            server = created
            workers = pool
            startDiscovery()
        } catch (e: Exception) {
            created.stop(0)
            pool.shutdownNow()
            throw e
        }
    }

    @Synchronized
    override fun stop() {
        discoverySocket?.close()
        discoverySocket = null
        discoveryThread?.interrupt()
        discoveryThread = null
        server?.stop(0)
        server = null
        workers?.shutdownNow()
        workers = null
    }

    /** UDP broadcast is only an address hint; the secret is NEVER advertised. */
    private fun startDiscovery() {
        try {
            val socket = DatagramSocket(LAN_DISCOVERY_PORT)
            socket.soTimeout = 800
            discoverySocket = socket
            discoveryThread = Thread({
                val label = (System.getenv("COMPUTERNAME") ?: "Biblioteka Windows")
                    .take(48).replace('|', ' ')
                val answer = (LAN_DISCOVERY_REPLY + "|" + label + "|" + hostId).encodeToByteArray()
                while (!socket.isClosed && !Thread.currentThread().isInterrupted) {
                    val buf = ByteArray(256)
                    val packet = DatagramPacket(buf, buf.size)
                    try {
                        socket.receive(packet)
                        val remote = packet.address.hostAddress.orEmpty()
                        val query = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                        if (isPrivateLanAddress(remote) && query == LAN_DISCOVERY_REQUEST) {
                            socket.send(DatagramPacket(answer, answer.size, packet.address, packet.port))
                        }
                    } catch (_: SocketTimeoutException) {
                        // Check for stop, then continue listening.
                    } catch (_: Exception) {
                        if (socket.isClosed) break
                    }
                }
            }, "biblioteka-lan-discovery").apply {
                isDaemon = true
                start()
            }
        } catch (_: Exception) {
            // A blocked UDP port must not prevent manual IP+code pairing.
            discoverySocket?.close()
            discoverySocket = null
        }
    }

    private fun keyFor(exchange: HttpExchange): String? {
        val peerId = exchange.requestHeaders.getFirst("X-Biblioteka-Peer")
            ?: return secret
        if (!isLanSecret(peerId)) return null
        return knownLanPeers(true).firstOrNull { it.id == peerId }?.secret
    }

    /** The first QR session is the explicit user's authorization to trust a phone. */
    private fun handlePair(exchange: HttpExchange) {
        try {
            if (exchange.requestMethod != "POST" ||
                exchange.requestURI.path != "/pair" ||
                !isPrivateLanAddress(exchange.remoteAddress.address.hostAddress)) {
                reply(exchange, 403, "Niedozwolone połączenie")
                return
            }
            val encrypted = exchange.requestBody.use { it.readLimited(3000) }.decodeToString()
            val plain = try {
                decryptLanPayload(encrypted, secret)
            } catch (_: Exception) {
                reply(exchange, 401, "Kod QR nieprawidłowy")
                return
            }
            val request = decodeLanPairRequest(plain)
            val inserted = synchronized(seenPairRequests) {
                if (request.id in seenPairRequests) false
                else {
                    seenPairRequests.add(request.id)
                    true
                }
            }
            if (!inserted) {
                reply(exchange, 409, "Parowanie zostało już wykorzystane")
                return
            }
            val saved = loadTrustedLanState()
            require(saved.peers.size < 24 && saved.peers.none { it.id == request.id }) {
                "Limit urządzeń lub powtórzony identyfikator"
            }
            val device = TrustedLanPeer(
                id = request.id,
                hostId = hostId,
                name = request.name,
                ip = exchange.remoteAddress.address.hostAddress,
                secret = request.secret,
                isHostSide = true,
            )
            saveTrustedLanState(saved.copy(peers = saved.peers + device))
            val ack = encodeLanPairAcknowledgement(request.id, hostId,
                (System.getenv("COMPUTERNAME") ?: "Biblioteka Windows").take(70))
            reply(exchange, 200, encryptLanPayload(ack, secret))
        } catch (_: Exception) {
            reply(exchange, 400, "Nie można zapisać sparowanego urządzenia")
        } finally {
            exchange.close()
        }
    }

    private fun handle(exchange: HttpExchange) {
        try {
            if (exchange.requestMethod != "POST" ||
                exchange.requestURI.path != "/sync" ||
                !isPrivateLanAddress(exchange.remoteAddress.address.hostAddress)
            ) {
                reply(exchange, 403, "Niedozwolone połączenie")
                return
            }
            val key = keyFor(exchange)
            if (key == null) {
                reply(exchange, 401, "Urządzenie nie jest już zaufane")
                return
            }
            val encoded = exchange.requestBody.use { it.readLimited(5_000_000) }.decodeToString()
            val plain = try {
                decryptLanPayload(encoded, key)
            } catch (_: Exception) {
                reply(exchange, 401, "Nieprawidłowy kod")
                return
            }
            val incoming = decodeSyncSnapshot(plain)
            val imported = runBlocking { repository.importMissingFromLan(incoming) }
            val outgoing = encodeSyncReply(
                runBlocking { repository.exportSyncSnapshot() },
                imported,
            )
            val response = encryptLanPayload(outgoing, key)
            reply(exchange, 200, response)
        } catch (_: Exception) {
            reply(exchange, 400, "Nie udało się odczytać danych synchronizacji")
        } finally {
            exchange.close()
        }
    }

    private fun handleMedia(exchange: HttpExchange) {
        try {
            if (exchange.requestMethod != "POST" ||
                exchange.requestURI.path != "/media" ||
                !isPrivateLanAddress(exchange.remoteAddress.address.hostAddress)
            ) {
                reply(exchange, 403, "Niedozwolone połączenie")
                return
            }
            val key = keyFor(exchange)
            if (key == null) {
                reply(exchange, 401, "Urządzenie nie jest już zaufane")
                return
            }
            val encrypted = exchange.requestBody.use {
                it.readLimited(LAN_MEDIA_PACKET_LIMIT)
            }.decodeToString()
            val plain = try {
                decryptLanPayload(encrypted, key)
            } catch (_: Exception) {
                reply(exchange, 401, "Nieprawidłowy kod")
                return
            }
            val request = decodeLanMediaPacket(plain)
            val knownCover = repository.books.value.any { book ->
                book.editions.any { it.coverUrl == request.reference }
            }
            if (!knownCover) {
                reply(exchange, 400, "Nieznana okładka")
                return
            }
            val response = when (request.action) {
                "get" -> {
                    val bytes = runBlocking { readLibraryImage(request.reference) }
                    if (bytes != null)
                        LanMediaPacket("ok", request.reference, bytes)
                    else LanMediaPacket("missing", request.reference)
                }
                "put" -> {
                    val bytes = request.bytes ?: error("Brak zawartości okładki")
                    runBlocking { saveSyncedLibraryImage(request.reference, bytes) }
                    LanMediaPacket("ok", request.reference)
                }
                else -> error("Nieprawidłowa operacja")
            }
            reply(exchange, 200, encryptLanPayload(encodeLanMediaPacket(response), key))
        } catch (_: Exception) {
            reply(exchange, 400, "Błąd odczytu lub zapisu okładki")
        } finally {
            exchange.close()
        }
    }

    private fun reply(exchange: HttpExchange, code: Int, content: String) {
        val bytes = content.encodeToByteArray()
        exchange.responseHeaders.add("Content-Type", "text/plain; charset=utf-8")
        exchange.sendResponseHeaders(code, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}

private fun InputStream.readLimited(max: Int): ByteArray {
    val data = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        require(data.size() + n <= max) { "Pakiet za duży" }
        data.write(buffer, 0, n)
    }
    return data.toByteArray()
}
