package org.example.project.core.sync

/** LAN-only IPv4 allowlist. Never send library snapshots to a public Internet host. */
fun isPrivateLanAddress(ip: String): Boolean {
    val parts = ip.split(".")
    if (parts.size != 4) return false
    val n = parts.map {
        if (it.isEmpty() || it.length > 3 || !it.all(Char::isDigit)) return false
        it.toIntOrNull() ?: return false
    }
    if (n.any { it !in 0..255 }) return false
    return n[0] == 10 ||
        (n[0] == 172 && n[1] in 16..31) ||
        (n[0] == 192 && n[1] == 168) ||
        (n[0] == 127 && n[1] == 0 && n[2] == 0 && n[3] == 1)
}

const val LAN_SYNC_PORT: Int = 18765
