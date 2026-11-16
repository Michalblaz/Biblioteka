package org.example.project.core.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

actual suspend fun fetchCatalogJson(url: String): ByteArray? = withContext(Dispatchers.IO) {
    require(
        url.matches(Regex("https://openlibrary\\.org/isbn/[A-Za-z0-9]+\\.json")) ||
        url.startsWith("https://openlibrary.org/search.json?isbn=") ||
        url.matches(Regex("https://data\\.bn\\.org\\.pl/api/institutions/bibs\\.json\\?title=[A-Za-z0-9%._~-]+&limit=[0-9]+")) ||
        url.matches(Regex("https://data\\.bn\\.org\\.pl/api/networks/bibs\\.json\\?title=[A-Za-z0-9%._~-]+&limit=[0-9]+")) ||
        url.matches(Regex("https://openlibrary\\.org/search\\.json\\?q=[A-Za-z0-9%._~-]+&fields=[a-z_,]+&limit=[0-9]+")) ||
        url.matches(Regex("https://www\\.googleapis\\.com/books/v1/volumes\\?q=[A-Za-z0-9%._~-]+&maxResults=[0-9]+")) ||
        url.matches(Regex("https://openlibrary\\.org/works/OL[0-9]+W/editions\\.json\\?limit=[0-9]+")) ||
        url.matches(Regex("https://data\\.bn\\.org\\.pl/api/institutions/bibs\\.json\\?isbnIssn=[A-Za-z0-9]+&limit=[0-9]+")) ||
        url.matches(Regex("https://data\\.bn\\.org\\.pl/api/networks/bibs\\.json\\?isbnIssn=[A-Za-z0-9]+&limit=[0-9]+")) ||
        url.matches(Regex("https://www\\.googleapis\\.com/books/v1/volumes\\?q=isbn:[A-Za-z0-9]+&maxResults=[0-9]+"))
    ) { "Nieobsługiwany adres katalogu" }
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 6000
    conn.readTimeout = 8000
    conn.setRequestProperty("User-Agent", "Biblioteka/0.1 (https://github.com/Michalblaz/Biblioteka)")
    try {
        if (conn.responseCode != 200 || conn.contentLengthLong > 1_500_000L) null
        else conn.inputStream.use { it.readLimited(1_500_000) }.takeIf { it.size <= 1_500_000 }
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
