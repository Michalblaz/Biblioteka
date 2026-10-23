package org.example.project.core.settings

import java.util.prefs.Preferences

private fun prefs() = Preferences.userRoot().node("org/example/project/biblioteka/appearance")

actual fun loadLibraryAppearance(): LibraryAppearance =
    runCatching {
        prefs().get("settings", null)?.let(::decodeAppearance) ?: LibraryAppearance()
    }.getOrDefault(LibraryAppearance())

actual fun storeLibraryAppearance(value: LibraryAppearance) {
    prefs().put("settings", encodeAppearance(value))
    prefs().flush()
}

actual fun isDesktopPlatform(): Boolean = true
