package org.example.project.core.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val MAX_ENTRIES = 4600
private const val MAX_TOTAL = 250 * 1024 * 1024

actual fun zipBackupEntries(entries: Map<String, ByteArray>): ByteArray {
    require(entries.size in 1..MAX_ENTRIES)
    val output = ByteArrayOutputStream()
    ZipOutputStream(output).use { zip ->
        for ((name, bytes) in entries) {
            require(name.length <= 100 && name.isNotBlank() &&
                !name.contains("..") && !name.startsWith("/") && !name.contains('\\'))
            require(bytes.size <= 8 * 1024 * 1024)
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }
    }
    return output.toByteArray()
}

actual fun unzipBackupEntries(bytes: ByteArray): Map<String, ByteArray> {
    require(bytes.size <= 240 * 1024 * 1024)
    val result = linkedMapOf<String, ByteArray>()
    var total = 0L
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            require(!entry.isDirectory && result.size < MAX_ENTRIES &&
                entry.name.length <= 100 && entry.name.isNotBlank() &&
                !entry.name.contains("..") && !entry.name.startsWith("/") &&
                !entry.name.contains('\\') && !result.containsKey(entry.name)) {
                "Niepoprawna struktura archiwum ZIP"
            }
            val content = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val n = zip.read(buffer)
                if (n < 0) break
                total += n
                require(total <= MAX_TOTAL && content.size() + n <= 8 * 1024 * 1024) {
                    "Archiwum ma zbyt duże lub nadmiarowe pliki"
                }
                content.write(buffer, 0, n)
            }
            result[entry.name] = content.toByteArray()
            zip.closeEntry()
        }
    }
    return result
}
