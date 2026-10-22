package org.example.project.core.sync

import org.example.project.core.model.BookCollection

fun collectionFingerprint(collection: BookCollection): String = stableSyncHash(
    listOf(collection.id, collection.name, collection.description)
        .joinToString("") { value -> value.length.toString() + ":" + value }
)
