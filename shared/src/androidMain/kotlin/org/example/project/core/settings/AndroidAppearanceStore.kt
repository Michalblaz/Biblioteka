package org.example.project.core.settings

import android.content.Context
import org.example.project.core.media.AndroidLibraryMediaContext

private fun prefs() = AndroidLibraryMediaContext.app
    .getSharedPreferences("biblioteka_appearance", Context.MODE_PRIVATE)

actual fun loadLibraryAppearance(): LibraryAppearance =
    runCatching {
        prefs().getString("settings", null)?.let(::decodeAppearance) ?: LibraryAppearance()
    }.getOrDefault(LibraryAppearance())

actual fun storeLibraryAppearance(value: LibraryAppearance) {
    check(prefs().edit().putString("settings", encodeAppearance(value)).commit()) {
        "Nie udało się zapisać ustawień wyglądu"
    }
}

actual fun isDesktopPlatform(): Boolean = false
