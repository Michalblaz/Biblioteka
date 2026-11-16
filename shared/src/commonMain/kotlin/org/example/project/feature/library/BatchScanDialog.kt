package org.example.project.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.project.core.catalog.IsbnLookupResult
import org.example.project.core.catalog.lookupIsbnOptions
import org.example.project.core.catalog.lookupBooksByTitle
import org.example.project.core.media.rememberLibraryIsbnScanner
import org.example.project.core.model.BookFormData
import org.example.project.core.model.isValidIsbn

data class BatchBookCandidate(
    val scannedIsbn: String,
    val editions: List<IsbnLookupResult>,
    val selectedEdition: Int = 0,
    val included: Boolean = true,
    val manualTitle: String = "",
    val manualAuthor: String = "",
    val recoveredFromTitle: Boolean = false,
) {
    val edition: IsbnLookupResult? get() = editions.getOrNull(selectedEdition)
}

fun canonicalBatchIsbn(value: String): String =
    value.uppercase().filter { it.isDigit() || it == 'X' }

fun batchCandidatesToForms(candidates: List<BatchBookCandidate>): List<BookFormData> =
    candidates.filter { it.included }.mapNotNull { candidate ->
        val edition = candidate.edition
        when {
            edition != null -> BookFormData(
                title = edition.title, author = edition.authors.ifBlank { candidate.manualAuthor },
                description = edition.description, publisher = edition.publisher,
                publicationYear = edition.publicationYear,
                // A work matched by title does not prove the ISBN of this physical copy.
                isbn = if (candidate.recoveredFromTitle) candidate.scannedIsbn
                    else edition.isbn.ifBlank { candidate.scannedIsbn },
                coverUrl = edition.coverUrl,
                seriesName = edition.seriesName.orEmpty(),
                seriesOrder = edition.seriesOrder,
            )
            candidate.manualTitle.isNotBlank() -> BookFormData(
                title = candidate.manualTitle.trim(),
                author = candidate.manualAuthor.trim(),
                isbn = candidate.scannedIsbn,
            )
            else -> null
        }
    }

@Composable
internal fun BatchScanDialog(
    alreadyOwned: Set<String>,
    onDismiss: () -> Unit,
    onImport: (List<BookFormData>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var typed by remember { mutableStateOf("") }
    var candidates by remember { mutableStateOf<List<BatchBookCandidate>>(emptyList()) }
    var pending by remember { mutableStateOf<Set<String>>(emptySet()) }
    var error by remember { mutableStateOf("") }
    var editIsbn by remember { mutableStateOf<String?>(null) }

    fun add(value: String) {
        val isbn = canonicalBatchIsbn(value)
        when {
            isbn.isBlank() || !isValidIsbn(isbn) -> error = "Niepoprawny ISBN."
            isbn in alreadyOwned -> error = "Ten ISBN jest już w Bibliotece: " + isbn
            candidates.any { it.scannedIsbn == isbn } || isbn in pending ->
                error = "Ten ISBN już znajduje się w kolejce."
            candidates.size + pending.size >= 70 -> error = "Limit: 70 ISBN na partię."
            else -> {
                pending = pending + isbn
                typed = ""
                error = ""
                scope.launch {
                    try {
                        val matches = withContext(Dispatchers.IO) {
                            lookupIsbnOptions(isbn).editions
                        }
                        if (matches.isEmpty()) {
                            candidates = candidates + BatchBookCandidate(isbn, emptyList())
                            error = "Brak danych dla " + isbn +
                                ". Wpisz sam tytuł lub wyszukaj po tytule."
                        } else candidates = candidates + BatchBookCandidate(isbn, matches)
                    } catch (e: Exception) {
                        candidates = candidates + BatchBookCandidate(isbn, emptyList())
                        error = "ISBN " + isbn + ": problem z katalogiem. " +
                            "Możesz dodać książkę podając sam tytuł."
                    } finally {
                        pending = pending - isbn
                    }
                }
            }
        }
    }

    val scanner = rememberLibraryIsbnScanner(
        onScanned = { add(it) },
        onError = { error = it },
    )
    val selected = batchCandidatesToForms(candidates)
    AlertDialog(
        onDismissRequest = { if (pending.isEmpty()) onDismiss() },
        title = { Text("Masowe dodawanie książek") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Skanuj kolejne ISBN lub wprowadź numery ręcznie. " +
                        "Sprawdź proponowane wydanie przed zapisaniem całej partii.",
                    fontSize = 12.sp,
                )
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = { Text("ISBN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { add(typed) }, enabled = typed.isNotBlank()) {
                        Text("Dodaj ISBN")
                    }
                    if (scanner != null) {
                        OutlinedButton(onClick = scanner) { Text("Skanuj następny") }
                    }
                }
                if (pending.isNotEmpty()) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Sprawdzam: " + pending.joinToString(), fontSize = 11.sp)
                }
                if (error.isNotBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
                Text(
                    "Rozpoznane: " + candidates.size + " • wybrane: " + selected.size,
                    style = MaterialTheme.typography.titleSmall,
                )
                candidates.forEach { c ->
                    Row(Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = c.included,
                            onCheckedChange = { flag ->
                                candidates = candidates.map {
                                    if (it.scannedIsbn == c.scannedIsbn)
                                        it.copy(included = flag) else it
                                }
                            },
                        )
                        Column(
                            Modifier.weight(1f).padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(c.edition?.title ?: c.manualTitle.ifBlank { c.scannedIsbn }, fontSize = 13.sp)
                            Text(
                                c.scannedIsbn + " • " +
                                    if (c.edition == null) "wymaga potwierdzenia tytułu"
                                    else c.edition!!.source,
                                fontSize = 11.sp,
                            )
                            if (c.editions.isEmpty() || c.selectedEdition < 0) {
                                OutlinedTextField(
                                    value = c.manualTitle,
                                    onValueChange = { value ->
                                        candidates = candidates.map {
                                            if (it.scannedIsbn == c.scannedIsbn)
                                                it.copy(manualTitle = value) else it
                                        }
                                    },
                                    label = { Text("Tytuł *") }, singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = c.manualAuthor,
                                    onValueChange = { value ->
                                        candidates = candidates.map {
                                            if (it.scannedIsbn == c.scannedIsbn)
                                                it.copy(manualAuthor = value) else it
                                        }
                                    },
                                    label = { Text("Autor (opcjonalnie)") }, singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                TextButton(
                                    enabled = c.manualTitle.trim().length >= 3 && c.scannedIsbn !in pending,
                                    onClick = {
                                        pending = pending + c.scannedIsbn
                                        scope.launch {
                                            try {
                                                val suggestions = withContext(Dispatchers.IO) {
                                                    lookupBooksByTitle(c.manualTitle, c.manualAuthor)
                                                }
                                                if (suggestions.isNotEmpty()) {
                                                    candidates = candidates.map {
                                                        if (it.scannedIsbn == c.scannedIsbn)
                                                            it.copy(editions = suggestions, selectedEdition = -1, recoveredFromTitle = true)
                                                        else it
                                                    }
                                                    editIsbn = c.scannedIsbn
                                                } else {
                                                    error = "Nie znaleziono danych dla tytułu. Możesz zapisać sam tytuł."
                                                }
                                            } catch (e: Exception) {
                                                error = e.message ?: "Nie udało się wyszukać tytułu."
                                            } finally {
                                                pending = pending - c.scannedIsbn
                                            }
                                        }
                                    },
                                ) { Text("Wyszukaj szczegóły po tytule") }
                            }
                        }
                        if (c.editions.isNotEmpty()) {
                            TextButton(onClick = { editIsbn = c.scannedIsbn }) {
                                Text("Wydanie")
                            }
                        }
                        TextButton(onClick = {
                            candidates = candidates.filterNot {
                                it.scannedIsbn == c.scannedIsbn
                            }
                        }) { Text("Usuń") }
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = pending.isEmpty() && selected.isNotEmpty(),
                onClick = { onImport(selected); onDismiss() },
            ) { Text("Dodaj " + selected.size) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zamknij") } },
    )

    candidates.firstOrNull { it.scannedIsbn == editIsbn }?.let { c ->
        AlertDialog(
            onDismissRequest = { editIsbn = null },
            title = { Text("Wybierz wydanie") },
            text = {
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                    c.editions.forEachIndexed { index, edition ->
                        Row(Modifier.fillMaxWidth().clickable {
                            candidates = candidates.map {
                                if (it.scannedIsbn == c.scannedIsbn)
                                    it.copy(selectedEdition = index) else it
                            }
                            editIsbn = null
                        }.padding(6.dp)) {
                            RadioButton(
                                selected = index == c.selectedEdition,
                                onClick = {
                                    candidates = candidates.map {
                                        if (it.scannedIsbn == c.scannedIsbn)
                                            it.copy(selectedEdition = index) else it
                                    }
                                    editIsbn = null
                                },
                            )
                            Column {
                                Text(edition.title)
                                Text(
                                    (if (edition.exactIsbn) "ISBN potwierdzony" else "Inne wydanie — sprawdź") +
                                        " • " + edition.source + " • " +
                                        (edition.language ?: "nieznany język") + " • " +
                                        edition.publisher,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editIsbn = null }) { Text("Zamknij") } },
        )
    }
}
