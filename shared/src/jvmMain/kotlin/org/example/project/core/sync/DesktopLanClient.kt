package org.example.project.core.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Client HTTP is only a carrier; actual library contents are AES-GCM encrypted. */
actual suspend fun requestLanExchange(ip: String, secret: String, plain: String, peerId: String?): String =
    withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        require(isPrivateLanAddress(cleanIp)) {
            "Podaj prywatny adres IPv4 komputera w tej samej sieci (np. 192.168.1.20)"
        }
        val request = encryptLanPayload(plain, secret).encodeToByteArray()
        require(request.size <= 5_000_000) { "Biblioteka jest za duża dla tego etapu synchronizacji" }
        val connection = URL("http://$cleanIp:$LAN_SYNC_PORT/sync").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 5000
        connection.readTimeout = 20000
        connection.doOutput = true
        if (peerId != null) {
            require(isLanSecret(peerId))
            connection.setRequestProperty("X-Biblioteka-Peer", peerId)
        }
        connection.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
        connection.setFixedLengthStreamingMode(request.size)
        try {
            connection.outputStream.use { it.write(request) }
            val responseCode = connection.responseCode
            if (responseCode != 200) {
                error(
                    if (responseCode == 401) "Nieprawidłowy kod parowania."
                    else "Komputer odrzucił połączenie (HTTP $responseCode)."
                )
            }
            val reply = connection.inputStream.use { it.readLimited(5_000_000) }.decodeToString()
            decryptLanPayload(reply, secret)
        } finally {
            connection.disconnect()
        }
    }

private fun InputStream.readLimited(max: Int): ByteArray {
    val data = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (true) {
        val n = read(buf)
        if (n < 0) break
        require(data.size() + n <= max) { "Odpowiedź jest za duża" }
        data.write(buf, 0, n)
    }
    return data.toByteArray()
}
