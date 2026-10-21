package org.example.project.core.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

actual suspend fun fetchOpenLibraryJson(url: String): ByteArray? = withContext(Dispatchers.IO) {
    require(url.startsWith("https://openlibrary.org/search.json?isbn=")) { "Nieobsługiwany adres katalogu" }
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 6000
    conn.readTimeout = 8000
    conn.setRequestProperty("User-Agent", "Biblioteka/0.1 (https://github.com/Michalblaz/Biblioteka)")
    try {
        if (conn.responseCode != 200 || conn.contentLengthLong > 512_000L) null
        else conn.inputStream.use { it.readLimited(512_000) }.takeIf { it.size <= 512_000 }
    } finally { conn.disconnect() }
}


private fun InputStream.readLimited(max: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(4096)
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        if (out.size() + read > max) return ByteArray(0)
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
