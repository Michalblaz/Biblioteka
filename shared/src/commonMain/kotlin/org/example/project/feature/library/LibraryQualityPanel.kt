package org.example.project.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.project.core.model.BookEdition
import org.example.project.core.model.BookFormData
import org.example.project.core.model.LibraryBook
import org.example.project.core.catalog.IsbnLookupResult
import org.example.project.core.designsystem.LibraryColors

/** No edits happen while scanning. Every proposed change requires approval. */
@Composable
internal fun LibraryQualityPanel(
    books: List<LibraryBook>,
    onOpenBook: (String) -> Unit,
    onAcceptSuggestion: suspend (String, IsbnLookupResult) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val duplicates = remember(books) { findDuplicateSuggestions(books) }
    val incomplete = remember(books) { findIncompleteBooks(books) }
    val scope = rememberCoroutineScope()
    val suggestions = remember { mutableStateMapOf<String, IsbnLookupResult>() }
    var onlyDuplicates by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var checkedCount by remember { mutableIntStateOf(0) }
    var batchOffset by remember { mutableIntStateOf(0) }
    var batchJob by remember { mutableStateOf<Job?>(null) }
    var notice by remember { mutableStateOf("") }
    var reviewId by remember { mutableStateOf<String?>(null) }
    var accepting by remember { mutableStateOf(false) }
    var acceptError by remember { mutableStateOf<String?>(null) }

    fun searchFor(book: LibraryBook) {
        if (scanning) return
        scope.launch {
            scanning = true
            notice = ""
            progress = 0
            total = 1
            checkedCount = 0
            try {
                val result = withContext(Dispatchers.IO) { findMetadataSuggestion(book) }
                if (result != null && enrichmentChanges(book, enrichedBookForm(book, result)).isNotEmpty()) {
                    suggestions[book.id] = result
                    reviewId = book.id
                    notice = "Znaleziono dane do zatwierdzenia."
                } else {
                    notice = "Nie znaleziono brakujących informacji dla tej książki."
                }
                checkedCount = 1
            } catch (e: Exception) {
                notice = e.message ?: "Wyszukiwanie nie powiodło się."
            } finally {
                progress = 1
                scanning = false
            }
        }
    }

    fun scanMissing() {
        if (scanning) return
        val startIndex = batchOffset.coerceIn(0, incomplete.size)
        val batch = incomplete.drop(startIndex).take(10).map { it.book }
        if (batch.isEmpty()) {
            batchOffset = 0
            notice = "Przeszukano wszystkie książki. Możesz ponowić wyszukiwanie."
            return
        }
        batchJob = scope.launch {
            scanning = true
            progress = 0
            total = batch.size
            checkedCount = 0
            notice = "Sprawdzam katalogi, bez zmieniania zapisanych książek."
            try {
                for (book in batch) {
                    val found = withContext(Dispatchers.IO) { findMetadataSuggestion(book) }
                    if (found != null &&
                        enrichmentChanges(book, enrichedBookForm(book, found)).isNotEmpty()) {
                        suggestions[book.id] = found
                    }
                    checkedCount++
                    progress++
                }
                notice = "Sprawdzono $checkedCount książek. Nowe propozycje: " +
                    suggestions.keys.count { id -> batch.any { it.id == id } } + "."
                batchOffset = (startIndex + batch.size).takeIf { it < incomplete.size } ?: 0
            } catch (e: CancellationException) {
                notice = "Zatrzymano po sprawdzeniu $progress książek."
                throw e
            } catch (e: Exception) {
                notice = "Wyszukiwanie przerwane: " + (e.message ?: "brak odpowiedzi katalogu")
            } finally {
                scanning = false
            }
        }
    }

    val reviewedBook = books.firstOrNull { it.id == reviewId }
    val proposed = suggestions[reviewId]
    if (reviewedBook != null && proposed != null) {
        val form = enrichedBookForm(reviewedBook, proposed)
        val changes = enrichmentChanges(reviewedBook, form)
        AlertDialog(
            onDismissRequest = { if (!accepting) reviewId = null },
            title = { Text("Uzupełnić tę książkę?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(reviewedBook.title, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        BookCover(form.title,
                            BookEdition(id = "enrichment", coverUrl = form.coverUrl),
                            Modifier.width(65.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Z katalogu: " + proposed.source,
                                style = MaterialTheme.typography.bodySmall)
                            Text(if (proposed.exactIsbn) "Wydanie potwierdzone ISBN"
                                else "Dopasowanie po tytule — sprawdź okładkę",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text("Zostaną uzupełnione: " + changes.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Istniejące dane, ISBN, tagi, półki i egzemplarze nie będą nadpisane.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    acceptError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (accepting) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(
                    enabled = changes.isNotEmpty() && !accepting,
                    onClick = {
                        accepting = true
                        acceptError = null
                        scope.launch {
                            try {
                                if (onAcceptSuggestion(reviewedBook.id, proposed)) {
                                    suggestions.remove(reviewedBook.id)
                                    reviewId = null
                                    notice = "Uzupełniono dane książki."
                                } else {
                                    acceptError = "Nie zapisano uzupełnień. Możesz spróbować ponownie."
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                acceptError = e.message ?: "Zapis nie powiódł się."
                            } finally {
                                accepting = false
                            }
                        }
                    },
                ) { Text("Uzupełnij") }
            },
            dismissButton = {
                TextButton(enabled = !accepting, onClick = {
                    suggestions.remove(reviewedBook.id)
                    reviewId = null
                }) { Text("Pomiń") }
            },
        )
    }

    LazyColumn(
        modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sprawdź bibliotekę", style = MaterialTheme.typography.headlineSmall,
                    color = LibraryColors.Paper)
                Text(
                    "Możliwe duplikaty: " + duplicates.size + " grup • brakujące informacje: " +
                        incomplete.size + " książek",
                    color = LibraryColors.Brass, fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !onlyDuplicates,
                        onClick = { onlyDuplicates = false }, label = { Text("Brakujące dane") })
                    FilterChip(selected = onlyDuplicates,
                        onClick = { onlyDuplicates = true }, label = { Text("Duplikaty") })
                }
                if (!onlyDuplicates && incomplete.isNotEmpty()) {
                    OutlinedButton(
                        enabled = !scanning,
                        onClick = ::scanMissing,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (scanning) "Sprawdzam katalogi…" else
                        if (batchOffset > 0) "Sprawdź kolejne książki (do 10)"
                        else "Znajdź brakujące dane (do 10)") }
                    if (scanning && total > 0) {
                        LinearProgressIndicator(
                            progress = { progress.toFloat() / total },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text("Sprawdzono $progress / $total",
                            color = LibraryColors.Muted, fontSize = 12.sp)
                        TextButton(onClick = { batchJob?.cancel() }) {
                            Text("Przerwij wyszukiwanie")
                        }
                    }
                    if (notice.isNotBlank()) {
                        Text(notice, color = LibraryColors.Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        if (onlyDuplicates) {
            if (duplicates.isEmpty()) {
                item { Text("Nie znaleziono potencjalnych duplikatów.", color = LibraryColors.Muted) }
            }
            items(duplicates, key = { group ->
                "dupe:" + group.books.map { it.id }.sorted().joinToString("|") + group.reason
            }) { group ->
                Column(
                    Modifier.fillMaxWidth().background(LibraryColors.Panel, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(group.reason, color = LibraryColors.Brass, fontSize = 13.sp)
                    group.books.forEach { book ->
                        Text(
                            book.title + " • " + book.authors.joinToString(", "),
                            modifier = Modifier.fillMaxWidth().clickable { onOpenBook(book.id) }
                                .padding(vertical = 5.dp),
                            color = LibraryColors.Paper,
                        )
                    }
                }
            }
            item {
                Text("Propozycje wymagają sprawdzenia. Nic nie jest automatycznie łączone ani usuwane.",
                    color = LibraryColors.Muted, fontSize = 11.sp)
            }
        } else {
            if (incomplete.isEmpty()) {
                item { Text("Wszystkie podstawowe informacje są uzupełnione.",
                    color = LibraryColors.Muted) }
            }
            items(incomplete, key = { "missing:" + it.book.id }) { issue ->
                val proposal = suggestions[issue.book.id]
                Column(
                    Modifier.fillMaxWidth().background(LibraryColors.Panel, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(issue.book.title, color = LibraryColors.Paper)
                    Text("Do uzupełnienia: " + issue.missing.joinToString(", "),
                        color = LibraryColors.Muted, fontSize = 12.sp)
                    if (proposal != null) {
                        OutlinedButton(onClick = { reviewId = issue.book.id }) {
                            Text("Sprawdź znalezione informacje")
                        }
                    } else {
                        TextButton(
                            enabled = !scanning,
                            onClick = { searchFor(issue.book) },
                        ) { Text("Wyszukaj tę książkę") }
                    }
                    TextButton(onClick = { onOpenBook(issue.book.id) }) {
                        Text("Otwórz książkę")
                    }
                }
            }
        }
    }
}
