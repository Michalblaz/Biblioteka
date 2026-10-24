package org.example.project.core.model

/** Limits protect database, LAN payloads and filtering performance. */
fun normalizeBookLabels(values: Iterable<String>): Set<String> =
    values.map { it.trim().replace(Regex("\\s+"), " ").take(48) }
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }
        .take(16)
        .toSet()

fun parseBookLabels(text: String): Set<String> =
    normalizeBookLabels(text.split(',', ';', '\n'))

fun formatBookLabels(values: Set<String>): String = values.sorted().joinToString(", ")
