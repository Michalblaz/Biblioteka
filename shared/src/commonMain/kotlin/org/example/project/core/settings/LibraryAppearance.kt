package org.example.project.core.settings

import kotlinx.serialization.json.*
import org.example.project.core.designsystem.LibraryVisualTheme

/**
 * Appearance is local to each device; not part of the SQLite book catalog or
 * the LAN snapshot. Images are private copies saved by LibraryMedia.
 */
enum class DesktopWindowMode {
    FULLSCREEN,
    WINDOWED,
}

expect fun isDesktopPlatform(): Boolean

data class LibraryAppearance(
    val theme: LibraryVisualTheme = LibraryVisualTheme.INK,
    val backgroundRef: String? = null,
    val emblemRef: String? = null,
    val backgroundDim: Int = 74,
    val useEmblemOnMissingCovers: Boolean = false,
    val autoLanSync: Boolean = false,
    val autoLanHost: Boolean = false,
    val libraryName: String = "",
    val showOpeningAnimation: Boolean = true,
    val openingMusic: Boolean = true,
    val ambientMusic: Boolean = true,
    val musicVolume: Int = 18,
    val audioRevision: Int = 0,
    val desktopWindowMode: DesktopWindowMode = DesktopWindowMode.FULLSCREEN,
)

fun encodeAppearance(value: LibraryAppearance): String = buildJsonObject {
    put("version", 1)
    put("theme", value.theme.name)
    put("background", value.backgroundRef)
    put("emblem", value.emblemRef)
    put("dim", value.backgroundDim)
    put("missingCovers", value.useEmblemOnMissingCovers)
    put("autoLanSync", value.autoLanSync)
    put("autoLanHost", value.autoLanHost)
    put("libraryName", value.libraryName.trim().take(64))
    put("openingAnimation", value.showOpeningAnimation)
    put("openingMusic", value.openingMusic)
    put("ambientMusic", value.ambientMusic)
    put("musicVolume", value.musicVolume.coerceIn(0, 100))
    put("audioRevision", value.audioRevision.coerceIn(0, 1000000))
    put("desktopWindowMode", value.desktopWindowMode.name)
}.toString()

fun decodeAppearance(input: String): LibraryAppearance {
    val root = Json.parseToJsonElement(input).jsonObject
    require(root["version"]?.jsonPrimitive?.int == 1)
    fun reference(key: String): String? {
        val value = root[key]?.jsonPrimitive?.contentOrNull ?: return null
        require(Regex("cover:[a-fA-F0-9-]{36}").matches(value)) {
            "Nieprawidłowy identyfikator grafiki"
        }
        return value
    }
    val theme = LibraryVisualTheme.entries.firstOrNull {
        it.name == root["theme"]?.jsonPrimitive?.contentOrNull
    } ?: LibraryVisualTheme.INK
    val dim = (root["dim"]?.jsonPrimitive?.intOrNull ?: 74).coerceIn(0, 95)
    return LibraryAppearance(
        theme = theme,
        backgroundRef = reference("background"),
        emblemRef = reference("emblem"),
        backgroundDim = dim,
        useEmblemOnMissingCovers = root["missingCovers"]?.jsonPrimitive?.booleanOrNull ?: false,
        autoLanSync = root["autoLanSync"]?.jsonPrimitive?.booleanOrNull ?: false,
        autoLanHost = root["autoLanHost"]?.jsonPrimitive?.booleanOrNull ?: false,
        libraryName = (root["libraryName"]?.jsonPrimitive?.contentOrNull ?: "").trim().take(64),
        showOpeningAnimation = root["openingAnimation"]?.jsonPrimitive?.booleanOrNull ?: true,
        openingMusic = root["openingMusic"]?.jsonPrimitive?.booleanOrNull ?: true,
        ambientMusic = root["ambientMusic"]?.jsonPrimitive?.booleanOrNull ?: true,
        musicVolume = (root["musicVolume"]?.jsonPrimitive?.intOrNull ?: 18).coerceIn(0, 100),
        audioRevision = (root["audioRevision"]?.jsonPrimitive?.intOrNull ?: 0).coerceIn(0, 1000000),
        desktopWindowMode = DesktopWindowMode.entries.firstOrNull {
            it.name == root["desktopWindowMode"]?.jsonPrimitive?.contentOrNull
        } ?: DesktopWindowMode.FULLSCREEN,
    )
}

expect fun loadLibraryAppearance(): LibraryAppearance
expect fun storeLibraryAppearance(value: LibraryAppearance)
