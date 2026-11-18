package org.example.project.core.catalog

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.example.project.core.database.currentTimeMillis

/**
 * In-memory per-session catalog cache. Never caches arbitrary URLs or personal data.
 * Includes short-lived negative cache entries to avoid hammering a 429-limited API.
 */
private data class CatalogCacheEntry(val bytes: ByteArray?, val expiresAt: Long)
private val catalogCacheLock = Mutex()
private val catalogEntries = LinkedHashMap<String, CatalogCacheEntry>()
private val hostLocks = mutableMapOf<String, Mutex>()
private val hostLastRequest = mutableMapOf<String, Long>()

internal suspend fun cachedCatalogJson(url: String): ByteArray? {
    val now = currentTimeMillis()
    val cached = catalogCacheLock.withLock { catalogEntries[url] }
    if (cached != null && cached.expiresAt > now) return cached.bytes?.copyOf()

    val host = url.substringAfter("https://").substringBefore('/')
    val hostMutex = catalogCacheLock.withLock {
        hostLocks.getOrPut(host) { Mutex() }
    }
    return hostMutex.withLock request@{
        // Another query for this host may have completed while we waited.
        val previous = catalogCacheLock.withLock { catalogEntries[url] }
        if (previous != null && previous.expiresAt > currentTimeMillis()) {
            return@request previous.bytes?.copyOf()
        }
        val lastRequest = catalogCacheLock.withLock { hostLastRequest[host] ?: 0L }
        val elapsed = currentTimeMillis() - lastRequest
        if (elapsed in 0L..649L) delay(650L - elapsed)
        // Requests for different providers can run in parallel; the map is shared.
        catalogCacheLock.withLock { hostLastRequest[host] = currentTimeMillis() }

        val fetched = fetchCatalogJson(url)
        // Never keep large responses in RAM. A missing response is retried soon.
        val cacheable = fetched?.takeIf { it.size <= 350_000 }
        val ttl = if (fetched == null) 45_000L else 6 * 60 * 60 * 1_000L
        catalogCacheLock.withLock {
            if (fetched == null || cacheable != null) {
                catalogEntries[url] = CatalogCacheEntry(cacheable?.copyOf(), currentTimeMillis() + ttl)
                while (catalogEntries.size > 32) {
                    catalogEntries.remove(catalogEntries.keys.first())
                }
            }
        }
        fetched
    }
}
