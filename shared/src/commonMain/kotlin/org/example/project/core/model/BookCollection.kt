package org.example.project.core.model

/** Custom shelf. A book may appear on multiple independent shelves. */
data class BookCollection(
    val id: String,
    val name: String,
    val description: String = "",
    val createdAtMillis: Long = 0L,
)
