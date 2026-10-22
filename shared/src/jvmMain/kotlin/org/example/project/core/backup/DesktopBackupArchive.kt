package org.example.project.core.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.example.project.core.media.readLibraryImage
import org.example.project.core.sync.SyncSnapshot
import org.example.project.core.sync.encodeSyncSnapshot
import org.example.project.core.sync.decodeSyncSnapshot
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val MAX_ARCHIVE = 160 * 1024 * 1024
private const val MAX_CONTENTS = 230 * 1024 * 1024
private const val MAX_COVER = 8 * 1024 * 1024
private const val MAX_ENTRIES = 4004
private val pattern = Regex("covers/[a-fA-F0-9]{8}(-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}\\.img")

actual suspend fun createLibraryBackupZip(snapshot: SyncSnapshot): ByteArray =
    withContext(Dispatchers.IO) {
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            zip.putNextEntry(ZipEntry("biblioteka-v1.json"))
            zip.write(encodeSyncSnapshot(snapshot).encodeToByteArray())
            zip.closeEntry()
            libraryBackupRefs(snapshot).sorted().forEach { ref ->
                val data = readLibraryImage(ref) ?: return@forEach
                require(data.size in 1..MAX_COVER) { "Okładka jest zbyt duża" }
                zip.putNextEntry(ZipEntry("covers/" + ref.removePrefix("cover:") + ".img"))
                zip.write(data)
                zip.closeEntry()
                require(buffer.size() <= MAX_ARCHIVE) {
                    "Kopia przekracza limit 160 MB. Podziel bibliotekę na mniejsze partie."
                }
            }
        }
        require(buffer.size() <= MAX_ARCHIVE) { "Zbyt duża kopia zapasowa" }
        buffer.toByteArray()
    }

actual suspend fun readLibraryBackupZip(bytes: ByteArray): LibraryBackupArchive =
    withContext(Dispatchers.IO) {
        require(bytes.size in 1..MAX_ARCHIVE) { "Archiwum musi mieć maks. 160 MB" }
        var metadata: String? = null
        val images = linkedMapOf<String, ByteArray>()
        var totalUncompressed = 0L
        var entries = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                require(entries <= MAX_ENTRIES) { "Za dużo plików w archiwum" }
                require(!entry.isDirectory) { "Katalogi nie są obsługiwane" }
                val name = entry.name
                val limit = when {
                    name == "biblioteka-v1.json" -> 3_000_000
                    pattern.matches(name) -> MAX_COVER
                    else -> throw IllegalArgumentException("Nieznany plik w archiwum")
                }
                val content = ByteArrayOutputStream()
                val tmp = ByteArray(8192)
                while (true) {
                    val n = zip.read(tmp)
                    if (n < 0) break
                    require(content.size() + n <= limit) { "Plik przekracza bezpieczny limit" }
                    totalUncompressed += n
                    require(totalUncompressed <= MAX_CONTENTS) { "Archiwum jest za duże" }
                    content.write(tmp, 0, n)
                }
                if (name == "biblioteka-v1.json") {
                    require(metadata == null) { "Powtórzone metadane" }
                    metadata = content.toByteArray().decodeToString()
                } else {
                    val ref = "cover:" + name.removePrefix("covers/").removeSuffix(".img")
                    require(images.put(ref, content.toByteArray()) == null) {
                        "Powtórzona okładka"
                    }
                }
                zip.closeEntry()
            }
        }
        val catalog = metadata ?: error("Brak danych biblioteki")
        val snapshot = decodeSyncSnapshot(catalog)
        require(images.keys.all { it in libraryBackupRefs(snapshot) }) {
            "Plik obrazu bez książki"
        }
        LibraryBackupArchive(snapshot, images)
    }
