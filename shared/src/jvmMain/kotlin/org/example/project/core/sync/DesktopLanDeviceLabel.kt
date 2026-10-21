package org.example.project.core.sync

actual fun localLanDeviceLabel(): String =
    (System.getenv("COMPUTERNAME") ?: System.getProperty("user.name") ?: "Komputer")
        .trim().take(70).ifBlank { "Komputer" }
