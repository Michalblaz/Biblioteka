package org.example.project.core.backup

import androidx.compose.runtime.Composable
import org.example.project.core.database.LibraryRepository
import org.example.project.core.media.saveSyncedLibraryImage
import org.example.project.core.sync.SyncImportResult
import org.example.project.core.sync.SyncSnapshot

/**
 * Portable ZIP archive of catalog metadata and all locally available library
 * covers. Format is versioned. No account credentials/paired LAN secrets.
 */
data class LibraryBackupArchive(
    val snapshot: SyncSnapshot,
    val images: Map<String, ByteArray>,
)

data class LibraryBackupImportReport(
    val imported: SyncImportResult,
    val imagesRestored: Int,
)

fun libraryBackupRefs(snapshot: SyncSnapshot): Set<String> =
    snapshot.books.flatMap { book -> book.editions.mapNotNull { it.coverUrl } }
        .filter { isLibraryBackupImageRef(it) }.toSet()

private val validRef = Regex("cover:[a-fA-F0-9]{8}(-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}")
fun isLibraryBackupImageRef(ref: String): Boolean = validRef.matches(ref)

expect suspend fun createLibraryBackupZip(snapshot: SyncSnapshot): ByteArray
expect suspend fun readLibraryBackupZip(bytes: ByteArray): LibraryBackupArchive

suspend fun importLibraryBackup(
    repository: LibraryRepository, backup: LibraryBackupArchive,
): LibraryBackupImportReport {
    require(backup.images.keys.all(::isLibraryBackupImageRef)) {
        "Archiwum zawiera nieprawidłowe ścieżki obrazów"
    }
    val allowed = libraryBackupRefs(backup.snapshot)
    require(backup.images.keys.all { it in allowed }) {
        "Archiwum zawiera pliki bez powiązanych książek"
    }
    backup.images.forEach { (ref, image) ->
        saveSyncedLibraryImage(ref, image)
    }
    // Three-way import is intentionally non-destructive for divergent books.
    val imported = repository.importMissingFromLan(backup.snapshot)
    return LibraryBackupImportReport(imported, backup.images.size)
}

@Composable
expect fun rememberLibraryBackupExporter(
    onSaved: () -> Unit,
    onError: (String) -> Unit,
): (ByteArray) -> Unit

@Composable
expect fun rememberLibraryBackupImporter(
    onLoaded: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit
