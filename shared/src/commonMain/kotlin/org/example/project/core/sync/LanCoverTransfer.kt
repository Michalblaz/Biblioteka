package org.example.project.core.sync

import org.example.project.core.media.readLibraryImage
import org.example.project.core.media.saveSyncedLibraryImage
import org.example.project.core.model.LibraryBook

data class LanCoverTransferResult(
    val uploaded: Int,
    val downloaded: Int,
    val failed: Int,
)

/**
 * Each cover is a separate encrypted 8 MB-limited transfer, so the 3 MB
 * metadata snapshot limit does not prevent importing full-size image files.
 * Both local storage backends keep the sender's UUID, not its file path.
 */
suspend fun synchronizeLanCovers(
    ip: String,
    secret: String,
    originallyLocal: List<LibraryBook>,
    afterMerge: List<LibraryBook>,
    peerId: String? = null,
): LanCoverTransferResult {
    val sourceRefs = originallyLocal.flatMap { book ->
        book.editions.mapNotNull { it.coverUrl }
    }.filter(::isSafeLanCoverReference).distinct()

    var uploaded = 0
    var downloaded = 0
    var failed = 0

    // First send the phone's local files to Windows, then request missing
    // Windows covers. If either side lacks an image, the metadata is retained.
    for (ref in sourceRefs) {
        val data = readLibraryImage(ref) ?: continue
        try {
            val response = decodeLanMediaPacket(
                requestLanMediaExchange(ip, secret,
                    encodeLanMediaPacket(LanMediaPacket("put", ref, data)), peerId)
            )
            if (response.action == "ok" && response.reference == ref) uploaded++
            else failed++
        } catch (_: Exception) { failed++ }
    }

    val allRefs = afterMerge.flatMap { book ->
        book.editions.mapNotNull { it.coverUrl }
    }.filter(::isSafeLanCoverReference).distinct()
    for (ref in allRefs) {
        if (readLibraryImage(ref) != null) continue
        try {
            val response = decodeLanMediaPacket(
                requestLanMediaExchange(ip, secret,
                    encodeLanMediaPacket(LanMediaPacket("get", ref)), peerId)
            )
            if (response.action == "ok" && response.reference == ref &&
                response.bytes != null) {
                saveSyncedLibraryImage(ref, response.bytes)
                downloaded++
            } else {
                failed++
            }
        } catch (_: Exception) { failed++ }
    }
    return LanCoverTransferResult(uploaded, downloaded, failed)
}
