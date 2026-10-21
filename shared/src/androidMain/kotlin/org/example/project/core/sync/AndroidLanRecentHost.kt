package org.example.project.core.sync

import org.example.project.core.media.AndroidLibraryMediaContext

private fun prefs() = AndroidLibraryMediaContext.app
    .getSharedPreferences("biblioteka_lan", android.content.Context.MODE_PRIVATE)

actual fun loadLastLanHostIp(): String =
    runCatching { prefs().getString("last_host", "").orEmpty() }
        .getOrDefault("").takeIf(::isPrivateLanAddress).orEmpty()

actual fun saveLastLanHostIp(ip: String) {
    require(isPrivateLanAddress(ip))
    prefs().edit().putString("last_host", ip).apply()
}
