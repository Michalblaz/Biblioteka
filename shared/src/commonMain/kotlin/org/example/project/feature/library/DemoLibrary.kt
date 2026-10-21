package org.example.project.feature.library

import org.example.project.core.model.*

/**
 * Dane demonstracyjne — NIE są jeszcze zapisywane na dysku.
 * Zastąpi je lokalne repozytorium SQLDelight w kolejnym etapie.
 */
fun demoLibraryBooks(): List<LibraryBook> = listOf(
    LibraryBook(
        id = "demo-kroniki",
        title = "Kroniki Zmierzchu",
        authors = listOf("A. Nowak"),
        description = "Przykładowa książka fantasy. Zademonstrowano dwa wydania z różnymi okładkami i trzy fizyczne egzemplarze.",
        seriesName = "Kroniki Zmierzchu",
        editions = listOf(
            BookEdition(
                id = "demo-kroniki-twarda",
                isbn13 = "9780000000001",
                publisher = "Wydawnictwo Przykład",
                publicationYear = 2018,
                binding = BookBinding.HARD,
                placeholderStyle = CoverStyle.NAVY,
            ),
            BookEdition(
                id = "demo-kroniki-miekka",
                isbn13 = "9780000000002",
                publisher = "Wydawnictwo Przykład",
                publicationYear = 2024,
                binding = BookBinding.SOFT,
                placeholderStyle = CoverStyle.PLUM,
            ),
        ),
        copies = listOf(
            BookCopy(id = "demo-k1", editionId = "demo-kroniki-twarda", location = "Regał A"),
            BookCopy(id = "demo-k2", editionId = "demo-kroniki-twarda", location = "Regał A"),
            BookCopy(id = "demo-k3", editionId = "demo-kroniki-miekka", location = "Regał B"),
        ),
        primaryEditionId = "demo-kroniki-twarda",
    ),
    LibraryBook(
        id = "demo-atlas",
        title = "Atlas Gwiazd",
        authors = listOf("K. Zielińska"),
        description = "Przykładowy tom o odkrywaniu niezwykłych miejsc i gwiazdozbiorów.",
        editions = listOf(
            BookEdition(
                id = "demo-atlas-1",
                publisher = "Wydawnictwo Przykład",
                publicationYear = 2022,
                binding = BookBinding.HARD,
                placeholderStyle = CoverStyle.AMBER,
            ),
        ),
        copies = listOf(BookCopy(id = "demo-a1", editionId = "demo-atlas-1")),
    ),
    LibraryBook(
        id = "demo-szept",
        title = "Szept Lasu",
        authors = listOf("M. Kowalska"),
        description = "Przykładowa opowieść osadzona w tajemniczym lesie.",
        editions = listOf(
            BookEdition(
                id = "demo-szept-1",
                publisher = "Wydawnictwo Przykład",
                publicationYear = 2021,
                binding = BookBinding.SOFT,
                placeholderStyle = CoverStyle.MOSS,
            ),
        ),
        copies = listOf(BookCopy(id = "demo-s1", editionId = "demo-szept-1")),
    ),
)
