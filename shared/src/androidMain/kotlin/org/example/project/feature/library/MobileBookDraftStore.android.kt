package org.example.project.feature.library

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import org.example.project.core.media.AndroidLibraryMediaContext

private const val DRAFT_PREFS = "biblioteka_book_draft"
private const val DRAFT_KEY = "new_book_v1"

internal actual suspend fun loadMobileBookDraft(): MobileBookDraft? = withContext(Dispatchers.IO) {
    runCatching {
        AndroidLibraryMediaContext.app.getSharedPreferences(DRAFT_PREFS, 0)
            .getString(DRAFT_KEY, null)?.let { Json.decodeFromString<MobileBookDraft>(it) }
    }.getOrNull()
}

internal actual suspend fun storeMobileBookDraft(draft: MobileBookDraft?) =
    withContext(Dispatchers.IO) {
        val prefs = AndroidLibraryMediaContext.app.getSharedPreferences(DRAFT_PREFS, 0)
        val editor = prefs.edit()
        if (draft == null) editor.remove(DRAFT_KEY)
        else editor.putString(DRAFT_KEY, Json.encodeToString(draft))
        editor.commit()
        Unit
    }
