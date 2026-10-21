package org.example.project.core.sync

import android.os.Build

actual fun localLanDeviceLabel(): String =
    (Build.MANUFACTURER.orEmpty() + " " + Build.MODEL.orEmpty())
        .trim().replace('|', ' ').take(70).ifBlank { "Telefon Android" }
