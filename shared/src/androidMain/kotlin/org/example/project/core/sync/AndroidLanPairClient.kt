package org.example.project.core.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Encrypted one-time QR authorization to install a per-device credential. */
actual suspend fun sendLanPairRequest(
    ip: String,
    sessionSecret: String,
    request: String,
): String = withContext(Dispatchers.IO) {
    require(isPrivateLanAddress(ip.trim()) && isLanSecret(sessionSecret))
    val bytes = encryptLanPayload(request, sessionSecret).encodeToByteArray()
    require(bytes.size < 3000)
    val connection = URL("http://" + ip.trim() + ":" + LAN_SYNC_PORT + "/pair")
        .openConnection() as HttpURLConnection
    connection.requestMethod = "POST"
    connection.connectTimeout = 5000
    connection.readTimeout = 12000
    connection.doOutput = true
    connection.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
    connection.setFixedLengthStreamingMode(bytes.size)
    try {
        connection.outputStream.use { it.write(bytes) }
        val status = connection.responseCode
        if (status != 200) {
            error(if (status == 401) "Kod QR wygasł lub jest nieprawidłowy."
                else "Komputer odrzucił parowanie (HTTP " + status + ").")
        }
        val response = connection.inputStream.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= 4000) { "Za duża odpowiedź parowania" }
                output.write(buffer, 0, count)
            }
            output.toByteArray().decodeToString()
        }
        decryptLanPayload(response, sessionSecret)
    } finally {
        connection.disconnect()
    }
}
