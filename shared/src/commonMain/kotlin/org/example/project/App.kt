package org.example.project

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import org.example.project.core.database.BookRepository
import org.example.project.core.designsystem.BibliotekaTheme
import org.example.project.feature.library.LibraryScreen

@Composable
fun App(repository: BookRepository) {
    val booksFlow = remember(repository) { repository.observeBooks() }
    val books by booksFlow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var openBookId by remember { mutableStateOf<String?>(null) }

    BibliotekaTheme {
        LibraryScreen(
            books = books,
            openBookId = openBookId,
            onOpenBook = { openBookId = it },
            onBack = { openBookId = null },
            onCreateBook = { title, author ->
                scope.launch { repository.addBook(title, author) }
            },
            onAddEdition = { bookId, publisher, binding ->
                scope.launch { repository.addEdition(bookId, publisher, binding) }
            },
            onAddCopy = { bookId, editionId ->
                scope.launch { repository.addCopy(bookId, editionId) }
            },
            onDeleteBook = { bookId ->
                scope.launch { repository.deleteBook(bookId) }
            },
            onMakeCoverPrimary = { bookId, editionId ->
                scope.launch { repository.setPrimaryEdition(bookId, editionId) }
            },
        )
    }
}
