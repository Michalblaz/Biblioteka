package org.example.project.core.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

actual suspend fun requestLanMediaExchange(ip: String, secret: String, plain: String, peerId: String?): String =
    withContext(Dispatchers.IO) {
        val address = ip.trim()
        require(isPrivateLanAddress(address)) { "Wymagany prywatny adres IPv4" }
        val outgoing = encryptLanPayload(plain, secret).encodeToByteArray()
        require(outgoing.size <= LAN_MEDIA_PACKET_LIMIT) { "Za duże zdjęcie okładki" }
        val connection = URL("http://" + address + ":" + LAN_SYNC_PORT + "/media")
            .openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 6000
        connection.readTimeout = 30_000
        connection.doOutput = true
        if (peerId != null) {
            require(isLanSecret(peerId))
            connection.setRequestProperty("X-Biblioteka-Peer", peerId)
        }
        connection.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
        connection.setFixedLengthStreamingMode(outgoing.size)
        try {
            connection.outputStream.use { it.write(outgoing) }
            val status = connection.responseCode
            if (status != 200) {
                error(if (status == 401) "Nieprawidłowy kod parowania"
                      else "Błąd przesyłania okładki (HTTP " + status + ")")
            }
            val encrypted = connection.inputStream.use { it.readMediaLimited() }.decodeToString()
            decryptLanPayload(encrypted, secret)
        } finally {
            connection.disconnect()
        }
    }

private fun InputStream.readMediaLimited(): ByteArray {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (true) {
        val n = read(buf)
        if (n < 0) break
        require(out.size() + n <= LAN_MEDIA_PACKET_LIMIT) { "Odpowiedź okładki za duża" }
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}
