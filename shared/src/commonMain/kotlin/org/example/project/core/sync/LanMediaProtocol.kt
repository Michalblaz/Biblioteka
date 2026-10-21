package org.example.project.core.sync

import kotlinx.serialization.json.*
import kotlin.io.encoding.Base64

const val LAN_COVER_LIMIT = 8 * 1024 * 1024
const val LAN_MEDIA_PACKET_LIMIT = 19 * 1024 * 1024
private val coverRefPattern =
    Regex("cover:[a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12}")

fun isSafeLanCoverReference(ref: String): Boolean = coverRefPattern.matches(ref)

data class LanMediaPacket(
    val action: String,
    val reference: String,
    val bytes: ByteArray? = null,
)

fun encodeLanMediaPacket(packet: LanMediaPacket): String {
    require(packet.action in setOf("get", "put", "ok", "missing"))
    require(isSafeLanCoverReference(packet.reference))
    require(packet.bytes == null || packet.bytes.size in 1..LAN_COVER_LIMIT)
    return JsonObject(buildMap {
        put("action", JsonPrimitive(packet.action))
        put("reference", JsonPrimitive(packet.reference))
        packet.bytes?.let { put("data", JsonPrimitive(Base64.Default.encode(it))) }
    }).toString()
}

fun decodeLanMediaPacket(text: String): LanMediaPacket {
    require(text.length <= 12_000_000) { "Pakiet okładki jest zbyt duży" }
    val obj = Json.parseToJsonElement(text) as? JsonObject ?: error("Niepoprawny pakiet okładki")
    val action = obj["action"]?.jsonPrimitive?.content.orEmpty()
    val reference = obj["reference"]?.jsonPrimitive?.content.orEmpty()
    require(action in setOf("get", "put", "ok", "missing"))
    require(isSafeLanCoverReference(reference)) { "Niepoprawny identyfikator okładki" }
    val bytes = obj["data"]?.jsonPrimitive?.contentOrNull?.let(Base64.Default::decode)
    require(bytes == null || bytes.size in 1..LAN_COVER_LIMIT)
    return LanMediaPacket(action, reference, bytes)
}

expect suspend fun requestLanMediaExchange(ip: String, secret: String, plain: String, peerId: String? = null): String
