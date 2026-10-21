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
import org.example.project.core.model.BookFormData
import org.example.project.core.model.CoverStyle
import org.example.project.core.model.EditionFormData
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
            onAddBook = { form ->
                val bookId = newRecordId()
                val editionId = newRecordId()
                val book = LibraryBook(
                    id = bookId,
                    title = form.title,
                    authors = form.authors(),
                    description = form.description,
                    seriesName = form.seriesName.ifBlank { null },
                    editions = listOf(
                        BookEdition(
                            id = editionId,
                            publisher = form.publisher.ifBlank { null },
                            isbn13 = form.isbn.ifBlank { null },
                            publicationYear = form.publicationYear,
                            binding = form.binding,
                        ),
                    ),
                    copies = listOf(BookCopy(id = newRecordId(), editionId = editionId)),
                    primaryEditionId = editionId,
                )
                save { repository.saveBook(book) }
            },
            onUpdateBook = { bookId, form ->
                save { repository.updateBookWithPrimaryEdition(bookId, form) }
            },
            onDeleteBook = { bookId ->
                save { repository.deleteBook(bookId) }
            },
            onAddEdition = { bookId, form ->
                val book = books.firstOrNull { it.id == bookId }
                if (book != null) {
                    val editionId = newRecordId()
                    val styles = CoverStyle.entries
                    val newEdition = BookEdition(
                        id = editionId,
                        publisher = form.publisher.ifBlank { null },
                        isbn13 = form.isbn.ifBlank { null },
                        publicationYear = form.publicationYear,
                        binding = form.binding,
                        placeholderStyle = styles[book.editions.size % styles.size],
                    )
                    save {
                        repository.addEdition(
                            bookId,
                            newEdition,
                            BookCopy(id = newRecordId(), editionId = editionId),
                        )
                    }
                }
            },
            onUpdateEdition = { bookId, editionId, form ->
                val edition = books.firstOrNull { it.id == bookId }
                    ?.editions?.firstOrNull { it.id == editionId }
                if (edition != null) {
                    save {
                        repository.updateEdition(
                            bookId,
                            edition.copy(
                                publisher = form.publisher.ifBlank { null },
                                isbn13 = form.isbn.ifBlank { null },
                                publicationYear = form.publicationYear,
                                binding = form.binding,
                            ),
                        )
                    }
                }
            },
            onDeleteEdition = { bookId, editionId ->
                save { repository.deleteEdition(bookId, editionId) }
            },
            onAddCopy = { bookId, editionId ->
                save {
                    repository.addCopy(
                        bookId,
                        BookCopy(id = newRecordId(), editionId = editionId),
                    )
                }
            },
            onDeleteCopy = { bookId, copyId ->
                save { repository.deleteCopy(bookId, copyId) }
            },
        )

        if (error != null) {
            AlertDialog(
                onDismissRequest = { error = null },
                title = { Text("Błąd zapisu") },
                text = { Text(error.orEmpty()) },
                confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
            )
        }
    }
}
