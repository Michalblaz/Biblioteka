package org.example.project.core.sync

import androidx.compose.runtime.Composable

/** Discovery is NOT authentication: the random session secret is still required. */
data class DiscoveredLanHost(val ip: String, val name: String, val hostId: String = "")

const val LAN_DISCOVERY_PORT = 18766
const val LAN_DISCOVERY_REQUEST = "BIBLIOTEKA_DISCOVER_V1"
const val LAN_DISCOVERY_REPLY = "BIBLIOTEKA_HOST_V1"

expect suspend fun discoverLanHosts(): List<DiscoveredLanHost>

fun isLanSecret(code: String): Boolean =
    code.length == 32 && code.all { it in "0123456789abcdefABCDEF" }

fun createLanPairingCode(ip: String, secret: String): String {
    require(isPrivateLanAddress(ip) && isLanSecret(secret))
    return "biblioteka-lan:v1:" + ip + ":" + secret.lowercase()
}

data class LanPairingData(val ip: String, val secret: String)

fun parseLanPairingCode(code: String): LanPairingData? {
    val fields = code.trim().split(":")
    if (fields.size != 4 || fields[0] != "biblioteka-lan" || fields[1] != "v1") return null
    if (!isPrivateLanAddress(fields[2]) || !isLanSecret(fields[3])) return null
    return LanPairingData(fields[2], fields[3].lowercase())
}

@Composable expect fun LanPairingQrCode(ip: String, secret: String)

@Composable expect fun rememberLanQrScanner(
    onScanned: (String) -> Unit,
    onError: (String) -> Unit,
): (() -> Unit)?
