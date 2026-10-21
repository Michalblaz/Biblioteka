package org.example.project.core.sync

import java.security.MessageDigest

actual fun stableSyncHash(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray())
        .joinToString("") { "%02x".format(it.toInt() and 255) }
