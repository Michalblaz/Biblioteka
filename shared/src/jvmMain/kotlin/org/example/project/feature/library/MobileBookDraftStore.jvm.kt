package org.example.project.feature.library

/** Desktop keeps using its existing editor dialog. */
internal actual suspend fun loadMobileBookDraft(): MobileBookDraft? = null
internal actual suspend fun storeMobileBookDraft(draft: MobileBookDraft?) = Unit
