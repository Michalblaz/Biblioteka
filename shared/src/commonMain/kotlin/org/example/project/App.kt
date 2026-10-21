package org.example.project

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.example.project.core.designsystem.BibliotekaTheme
import org.example.project.feature.library.LibraryScreen
import org.example.project.feature.library.demoLibraryBooks

@Composable
fun App() {
    // Pierwszy etap: stan tylko w pamięci. Docelowo Flow z lokalnego Repository.
    var books by remember { mutableStateOf(demoLibraryBooks()) }
    var openBookId by remember { mutableStateOf<String?>(null) }

    BibliotekaTheme {
        LibraryScreen(
            books = books,
            openBookId = openBookId,
            onOpenBook = { openBookId = it },
            onBack = { openBookId = null },
            onMakeCoverPrimary = { bookId, editionId ->
                books = books.map { book ->
                    if (book.id == bookId) book.withPrimaryEdition(editionId) else book
                }
            },
        )
    }
}
