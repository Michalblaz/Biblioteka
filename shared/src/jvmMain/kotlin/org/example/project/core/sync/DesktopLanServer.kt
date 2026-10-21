package org.example.project.core.sync

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.example.project.core.database.LibraryRepository
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.concurrent.Executors
import java.util.concurrent.ExecutorService

actual fun createLanServer(repository: LibraryRepository): LocalLanServer? =
    DesktopLanServer(repository)

private class DesktopLanServer(private val repository: LibraryRepository) : LocalLanServer {
    override val secret: String = newLanSecret()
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

    @Synchronized
    override fun start() {
        if (server != null) return
        val created = HttpServer.create(InetSocketAddress("0.0.0.0", LAN_SYNC_PORT), 8)
        val pool = Executors.newFixedThreadPool(2) { task ->
            Thread(task, "biblioteka-lan-sync").apply { isDaemon = true }
        }
        created.executor = pool
        created.createContext("/sync") { exchange -> handle(exchange) }
        try {
            created.start()
            server = created
            workers = pool
        } catch (e: Exception) {
            created.stop(0)
            pool.shutdownNow()
            throw e
        }
    }

    @Synchronized
    override fun stop() {
        server?.stop(0)
        server = null
        workers?.shutdownNow()
        workers = null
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
            val encoded = exchange.requestBody.use { it.readLimited(5_000_000) }.decodeToString()
            val plain = try {
                decryptLanPayload(encoded, secret)
            } catch (_: Exception) {
                reply(exchange, 401, "Nieprawidłowy kod")
                return
            }
            val incoming = decodeSyncSnapshot(plain)
            val imported = runBlocking { repository.importMissingFromLan(incoming) }
            val outgoing = encodeSyncReply(
                SyncSnapshot(repository.books.value, repository.collections.value),
                imported,
            )
            val response = encryptLanPayload(outgoing, secret)
            reply(exchange, 200, response)
        } catch (_: Exception) {
            reply(exchange, 400, "Nie udało się odczytać danych synchronizacji")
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
