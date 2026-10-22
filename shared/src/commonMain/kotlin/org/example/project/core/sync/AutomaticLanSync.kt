package org.example.project.core.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.example.project.core.database.LibraryRepository

/** Foreground-only. Never publishes a listening port or connects to untrusted peers. */
data class AutomaticLanSyncResult(
    val host: String,
    val importedBooks: Int,
    val updatedBooks: Int,
    val downloadedCovers: Int,
    val conflicts: Int,
    val updatedCollections: Int,
    val collectionConflicts: Int,
)

suspend fun syncTrustedLanComputerOnce(repository: LibraryRepository): AutomaticLanSyncResult? {
    val trusted = withContext(Dispatchers.IO) { knownLanPeers(false) }
    if (trusted.isEmpty()) return null
    val discovered = discoverLanHosts()
    val destinations = trusted.flatMap { peer ->
        val matches = discovered.filter { it.hostId == peer.hostId && it.hostId.isNotBlank() }
            .map { it.ip }
        (matches + peer.ip).filter(::isPrivateLanAddress).distinct()
            .map { ip -> peer to ip }
    }
    var lastFailure: Exception? = null
    for ((peer, ip) in destinations) {
        try {
            val local = repository.exportSyncSnapshot()
            val reply = decodeSyncReply(requestLanExchange(
                ip, peer.secret, encodeSyncSnapshot(local), peer.id,
            ))
            val imported = repository.importMissingFromLan(reply.snapshot)
            updateTrustedLanPeerIp(peer.id, ip)
            val covers = synchronizeLanCovers(
                ip = ip, secret = peer.secret, peerId = peer.id,
                originallyLocal = local.books,
                afterMerge = repository.books.value,
            )
            return AutomaticLanSyncResult(
                host = peer.name,
                importedBooks = imported.importedBooks,
                updatedBooks = imported.updatedBooks,
                downloadedCovers = covers.downloaded,
                conflicts = (reply.serverConflicts + imported.conflictingTitles).distinct().size,
                updatedCollections = imported.updatedCollections + reply.serverUpdatedCollections,
                collectionConflicts = (imported.conflictingCollections +
                    reply.serverCollectionConflicts).distinct().size,
            )
        } catch (e: Exception) {
            lastFailure = e
        }
    }
    if (lastFailure != null) throw lastFailure
    return null
}
