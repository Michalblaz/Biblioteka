package org.example.project.core.sync

import kotlinx.serialization.json.*

/**
 * Long-lived peer credentials. Only per-device secrets, never the QR/session secret,
 * are persisted in OS-user-protected storage.
 */
data class TrustedLanPeer(
    val id: String,
    val hostId: String,
    val name: String,
    val ip: String,
    val secret: String,
    val isHostSide: Boolean,
)

data class TrustedLanState(
    val hostId: String = "",
    val peers: List<TrustedLanPeer> = emptyList(),
)

expect fun localLanDeviceLabel(): String
expect fun loadTrustedLanState(): TrustedLanState
expect fun saveTrustedLanState(value: TrustedLanState)

private val parser = Json { ignoreUnknownKeys = false }

fun encodeTrustedLanState(value: TrustedLanState): String =
    buildJsonObject {
        put("version", 1)
        put("hostId", value.hostId)
        putJsonArray("peers") {
            value.peers.forEach { peer ->
                add(buildJsonObject {
                    put("id", peer.id)
                    put("hostId", peer.hostId)
                    put("name", peer.name)
                    put("ip", peer.ip)
                    put("secret", peer.secret)
                    put("hostSide", peer.isHostSide)
                })
            }
        }
    }.toString()

fun decodeTrustedLanState(raw: String): TrustedLanState {
    val root = parser.parseToJsonElement(raw).jsonObject
    require(root["version"]?.jsonPrimitive?.int == 1)
    val host = root["hostId"]?.jsonPrimitive?.content.orEmpty()
    val peers = root["peers"]?.jsonArray?.map { item ->
        val it = item.jsonObject
        TrustedLanPeer(
            id = it.getValue("id").jsonPrimitive.content,
            hostId = it.getValue("hostId").jsonPrimitive.content,
            name = it.getValue("name").jsonPrimitive.content,
            ip = it.getValue("ip").jsonPrimitive.content,
            secret = it.getValue("secret").jsonPrimitive.content,
            isHostSide = it.getValue("hostSide").jsonPrimitive.boolean,
        )
    }.orEmpty()
    require(peers.size <= 24)
    require(peers.all { isLanSecret(it.id) && isLanSecret(it.secret) &&
        isLanSecret(it.hostId) && it.name.length in 1..70 &&
        (it.isHostSide || isPrivateLanAddress(it.ip)) })
    require(host.isBlank() || isLanSecret(host))
    require(peers.map { it.id to it.isHostSide }.distinct().size == peers.size)
    return TrustedLanState(host, peers)
}

/** Host identifier is public, but is not a credential. */
fun getOrCreateLanHostId(): String {
    val state = loadTrustedLanState()
    if (state.hostId.isNotEmpty()) return state.hostId
    val id = newLanSecret()
    saveTrustedLanState(state.copy(hostId = id))
    return id
}

fun knownLanPeers(hostSide: Boolean): List<TrustedLanPeer> =
    loadTrustedLanState().peers.filter { it.isHostSide == hostSide }

fun forgetLanPeer(id: String) {
    val state = loadTrustedLanState()
    saveTrustedLanState(state.copy(peers = state.peers.filterNot { it.id == id }))
}

fun updateTrustedLanPeerIp(id: String, ip: String) {
    require(isPrivateLanAddress(ip))
    val current = loadTrustedLanState()
    if (current.peers.none { it.id == id && !it.isHostSide }) return
    saveTrustedLanState(current.copy(peers = current.peers.map {
        if (it.id == id && !it.isHostSide) it.copy(ip = ip) else it
    }))
}

/** Read-only discovery strings carry no key material. */
fun decodeLanDiscoveryHost(ip: String, message: String): DiscoveredLanHost? {
    if (!isPrivateLanAddress(ip) || !message.startsWith(LAN_DISCOVERY_REPLY + "|")) return null
    val parts = message.split("|", limit = 3)
    if (parts.size < 2) return null
    val hostId = parts.getOrNull(2).orEmpty().takeIf(::isLanSecret).orEmpty()
    return DiscoveredLanHost(ip, parts[1].take(60).ifBlank { "Komputer" }, hostId)
}

/** Pairing POST uses the QR secret; paired sync uses the returned unique peer secret. */
data class LanPairRequest(val id: String, val name: String, val secret: String)

fun encodeLanPairRequest(request: LanPairRequest): String {
    require(isLanSecret(request.id) && isLanSecret(request.secret))
    require(request.name.length in 1..70)
    return buildJsonObject {
        put("version", 1); put("id", request.id)
        put("name", request.name); put("secret", request.secret)
    }.toString()
}

fun decodeLanPairRequest(raw: String): LanPairRequest {
    require(raw.length < 1000)
    val json = parser.parseToJsonElement(raw).jsonObject
    require(json.getValue("version").jsonPrimitive.int == 1)
    val request = LanPairRequest(
        id = json.getValue("id").jsonPrimitive.content,
        name = json.getValue("name").jsonPrimitive.content,
        secret = json.getValue("secret").jsonPrimitive.content,
    )
    encodeLanPairRequest(request)
    return request
}

fun encodeLanPairAcknowledgement(id: String, hostId: String, name: String): String =
    buildJsonObject {
        put("version", 1); put("id", id)
        put("hostId", hostId); put("name", name)
    }.toString()

fun decodeLanPairAcknowledgement(raw: String): Triple<String, String, String> {
    val item = parser.parseToJsonElement(raw).jsonObject
    require(item.getValue("version").jsonPrimitive.int == 1)
    val id = item.getValue("id").jsonPrimitive.content
    val host = item.getValue("hostId").jsonPrimitive.content
    val name = item.getValue("name").jsonPrimitive.content
    require(isLanSecret(id) && isLanSecret(host) && name.length in 1..70)
    return Triple(id, host, name)
}

expect suspend fun sendLanPairRequest(ip: String, sessionSecret: String, request: String): String

suspend fun pairLanComputer(ip: String, sessionSecret: String, name: String): TrustedLanPeer {
    require(isPrivateLanAddress(ip) && isLanSecret(sessionSecret))
    val normalizedName = name.trim().take(70)
    require(normalizedName.isNotBlank())
    val id = newLanSecret()
    val key = newLanSecret()
    val result = sendLanPairRequest(ip, sessionSecret,
        encodeLanPairRequest(LanPairRequest(id, normalizedName, key)))
    val ack = decodeLanPairAcknowledgement(result)
    require(ack.first == id) { "Komputer nie potwierdził parowania." }
    val peer = TrustedLanPeer(id, ack.second, ack.third, ip, key, false)
    val state = loadTrustedLanState()
    require(state.peers.size < 24) { "Za dużo sparowanych urządzeń" }
    saveTrustedLanState(state.copy(peers = state.peers + peer))
    return peer
}
