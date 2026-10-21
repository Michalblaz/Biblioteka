package org.example.project.core.sync

import java.util.prefs.Preferences

private fun prefs() = Preferences.userRoot().node("org/example/project/biblioteka/lan")

actual fun loadLastLanHostIp(): String =
    runCatching { prefs().get("last_host", "") }.getOrDefault("")
        .takeIf(::isPrivateLanAddress).orEmpty()

actual fun saveLastLanHostIp(ip: String) {
    require(isPrivateLanAddress(ip))
    runCatching { prefs().put("last_host", ip) }
}
