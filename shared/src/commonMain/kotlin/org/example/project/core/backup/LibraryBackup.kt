package org.example.project.core.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import org.example.project.core.database.LibraryRepository
import org.example.project.core.media.readLibraryImage
import org.example.project.core.media.saveSyncedLibraryImage
import org.example.project.core.model.LibraryBook
import org.example.project.core.sync.SyncSnapshot
import org.example.project.core.sync.decodeSyncSnapshot
import org.example.project.core.sync.encodeSyncSnapshot

/** Private data; ZIP is intentionally not encrypted. Never includes pairing credentials. */
private const val MAX_ZIP_BYTES = 240 * 1024 * 1024
private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
private const val MAX_JSON_BYTES = 2_700_000
private val coverId = Regex("cover:[a-fA-F0-9]{8}(?:-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}")
private val chunkName = Regex("catalog/books/[0-9]{4}\\.json")
private val imageName = Regex("covers/[a-fA-F0-9]{8}(?:-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}\\.img")

data class BackupRestoreResult(
    val newBooks: Int,
    val updatedBooks: Int,
    val newCollections: Int,
    val conflicts: Int,
    val importedImages: Int,
    val existingImages: Int,
)

expect fun zipBackupEntries(entries: Map<String, ByteArray>): ByteArray
expect fun unzipBackupEntries(bytes: ByteArray): Map<String, ByteArray>

suspend fun createLibraryBackup(repository: LibraryRepository): ByteArray = withContext(Dispatchers.IO) {
    val original = repository.exportSyncSnapshot()
    require(original.books.size <= 4000 && original.collections.size <= 1000) {
        "Zbyt dużo danych dla aktualnego formatu kopii"
    }
    val files = linkedMapOf<String, ByteArray>()
    val shelves = encodeSyncSnapshot(SyncSnapshot(emptyList(), original.collections))
    require(shelves.encodeToByteArray().size <= MAX_JSON_BYTES)
    files["catalog/collections.json"] = shelves.encodeToByteArray()
    var offset = 0
    var partNumber = 0
    while (offset < original.books.size) {
        val selection = mutableListOf<LibraryBook>()
        var payload = ""
        while (offset < original.books.size && selection.size < 80) {
            val next = selection + original.books[offset]
            val test = encodeSyncSnapshot(SyncSnapshot(next, original.collections))
            if (test.encodeToByteArray().size > MAX_JSON_BYTES) {
                require(selection.isNotEmpty()) { "Pojedyncza książka jest zbyt duża" }
                break
            }
            selection += original.books[offset]
            offset++
            payload = test
        }
        val name = "catalog/books/" + partNumber.toString().padStart(4, '0') + ".json"
        files[name] = payload.encodeToByteArray()
        partNumber++
    }
    val refs = original.books.flatMap { it.editions }.mapNotNull { it.coverUrl }
        .filter(coverId::matches).distinct()
    var images = 0
    for (ref in refs) {
        val bytes = readLibraryImage(ref) ?: continue
        if (bytes.size !in 1..MAX_IMAGE_BYTES) continue
        files["covers/" + ref.removePrefix("cover:") + ".img"] = bytes
        images++
    }
    files["manifest.json"] = buildJsonObject {
        put("format", "BibliotekaBackup")
        put("version", 1)
        put("books", original.books.size)
        put("collections", original.collections.size)
        put("images", images)
        put("parts", partNumber)
    }.toString().encodeToByteArray()
    val result = zipBackupEntries(files)
    require(result.size <= MAX_ZIP_BYTES) { "Kopia jest większa niż 240 MB" }
    result
}

suspend fun restoreLibraryBackup(
    repository: LibraryRepository, zip: ByteArray,
): BackupRestoreResult = withContext(Dispatchers.IO) {
    require(zip.size in 30..MAX_ZIP_BYTES) { "Niepoprawny rozmiar kopii" }
    val files = unzipBackupEntries(zip)
    val manifest = files["manifest.json"]?.decodeToString()
        ?.let { Json.parseToJsonElement(it) as? JsonObject }
        ?: error("Brak manifestu kopii")
    require(manifest["format"]?.jsonPrimitive?.content == "BibliotekaBackup" &&
        manifest["version"]?.jsonPrimitive?.int == 1) { "Nieznana wersja kopii" }
    fun number(key: String) = manifest[key]?.jsonPrimitive?.intOrNull
        ?: error("Brak pola " + key)
    val count = number("books")
    val shelfCount = number("collections")
    val imageCount = number("images")
    val parts = number("parts")
    require(count in 0..4000 && shelfCount in 0..1000 &&
        imageCount in 0..4000 && parts in 0..4000) { "Błędny manifest" }
    require(files.keys.all {
        it == "manifest.json" || it == "catalog/collections.json" ||
            chunkName.matches(it) || imageName.matches(it)
    }) { "Nieznane pliki w kopii" }

    // Validate every entry and all metadata BEFORE writing to SQLite.
    val shelves = decodeSyncSnapshot(
        (files["catalog/collections.json"] ?: error("Brak danych półek")).decodeToString()
    )
    require(shelves.books.isEmpty() && shelves.collections.size == shelfCount)
    val books = mutableListOf<LibraryBook>()
    for (i in 0 until parts) {
        val path = "catalog/books/" + i.toString().padStart(4, '0') + ".json"
        val decoded = decodeSyncSnapshot((files[path] ?: error("Brak " + path)).decodeToString())
        require(decoded.deletions.isEmpty() && decoded.resolutions.isEmpty() &&
            decoded.collections == shelves.collections) { "Niespójne dane kopii" }
        books += decoded.books
    }
    require(books.size == count && books.map { it.id }.distinct().size == books.size &&
        files.keys.count(chunkName::matches) == parts &&
        files.keys.count(imageName::matches) == imageCount) {
        "Kopia niekompletna lub zawiera duplikaty"
    }
    val refs = books.flatMap { it.editions }.mapNotNull { it.coverUrl }.toSet()
    val images = files.filterKeys(imageName::matches)
    require(images.all { (name, bytes) ->
        val reference = "cover:" + name.removePrefix("covers/").removeSuffix(".img")
        reference in refs && bytes.size in 1..MAX_IMAGE_BYTES
    }) { "Uszkodzona lub nieznana okładka" }

    // This deliberately MERGES instead of silently overwriting existing books.
    var added = 0
    var changed = 0
    var collections = 0
    var conflicts = 0
    if (books.isEmpty()) {
        collections = repository.importMissingFromLan(
            SyncSnapshot(emptyList(), shelves.collections)
        ).importedCollections
    } else for (chunk in books.chunked(40)) {
        val result = repository.importMissingFromLan(
            SyncSnapshot(chunk, shelves.collections)
        )
        added += result.importedBooks
        changed += result.updatedBooks
        collections += result.importedCollections
        conflicts += result.conflictingTitles.size
    }
    var copied = 0
    var existing = 0
    for ((path, bytes) in images) {
        val ref = "cover:" + path.removePrefix("covers/").removeSuffix(".img")
        if (readLibraryImage(ref) != null) {
            existing++
        } else {
            saveSyncedLibraryImage(ref, bytes)
            copied++
        }
    }
    BackupRestoreResult(added, changed, collections, conflicts, copied, existing)
}
