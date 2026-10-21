package org.example.project.core.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
        else conn.inputStream.use { it.readNBytes(512_001) }.takeIf { it.size <= 512_000 }
    } finally { conn.disconnect() }
}
