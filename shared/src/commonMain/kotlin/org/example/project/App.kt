package org.example.project

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.project.core.database.LibraryRepository
import org.example.project.core.database.newRecordId
import org.example.project.core.designsystem.BibliotekaTheme
import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookEdition
import org.example.project.core.model.CoverStyle
import org.example.project.core.model.LibraryBook
import org.example.project.feature.library.LibraryScreen

@Composable
fun App(repository: LibraryRepository) {
    val books by repository.books.collectAsState()
    val scope = rememberCoroutineScope()
    var openBookId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save(operation: suspend () -> Unit) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { operation() }
            } catch (e: Exception) {
                error = e.message ?: "Nie udało się zapisać zmian."
            }
        }
    }

    BibliotekaTheme {
        LibraryScreen(
            books = books,
            openBookId = openBookId,
            onOpenBook = { openBookId = it },
            onBack = { openBookId = null },
            onMakeCoverPrimary = { bookId, editionId ->
                save { repository.setPrimaryEdition(bookId, editionId) }
            },
            onAddBook = { title, author ->
                val id = newRecordId()
                val editionId = newRecordId()
                val book = LibraryBook(
                    id = id,
                    title = title,
                    authors = listOfNotNull(author.takeIf { it.isNotBlank() }),
                    editions = listOf(BookEdition(id = editionId)),
                    copies = listOf(BookCopy(id = newRecordId(), editionId = editionId)),
                    primaryEditionId = editionId,
                )
                save { repository.saveBook(book) }
            },
            onAddEdition = { bookId, publisher, isbn ->
                val book = books.firstOrNull { it.id == bookId }
                if (book != null) {
                    val editionId = newRecordId()
                    val styles = CoverStyle.entries
                    val newEdition = BookEdition(
                        id = editionId,
                        publisher = publisher.ifBlank { null },
                        isbn13 = isbn.ifBlank { null },
                        placeholderStyle = styles[book.editions.size % styles.size],
                    )
                    save {
                        repository.saveBook(
                            book.copy(
                                editions = book.editions + newEdition,
                                copies = book.copies + BookCopy(
                                    id = newRecordId(),
                                    editionId = editionId,
                                ),
                            )
                        )
                    }
                }
            },
            onAddCopy = { bookId, editionId ->
                val book = books.firstOrNull { it.id == bookId }
                if (book != null && book.editions.any { it.id == editionId }) {
                    save {
                        repository.saveBook(
                            book.copy(
                                copies = book.copies + BookCopy(
                                    id = newRecordId(),
                                    editionId = editionId,
                                ),
                            )
                        )
                    }
                }
            },
        )
        if (error != null) {
            AlertDialog(
                onDismissRequest = { error = null },
                title = { Text("Błąd zapisu") },
                text = { Text(error.orEmpty()) },
                confirmButton = {
                    TextButton(onClick = { error = null }) { Text("OK") }
                },
            )
        }
    }
}
