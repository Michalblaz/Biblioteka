package org.example.project.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.project.core.catalog.*
import org.example.project.core.media.rememberLibraryCoverCamera
import org.example.project.core.media.rememberLibraryCoverPicker
import org.example.project.core.media.rememberLibraryIsbnScanner
import org.example.project.core.media.saveLibraryImage
import org.example.project.core.model.BookEdition
import org.example.project.core.model.isValidIsbn
import org.example.project.core.settings.isDesktopPlatform

/**
 * One place for code scanner, offline photographed-cover OCR and title/author search.
 * Metadata from uncertain matches is only applied after user confirms a candidate.
 */
@Composable
internal fun BookDiscoveryAssist(
    title: String,
    author: String,
    isbn: String,
    startWithPhoto: Boolean = false,
    startWithScanner: Boolean = false,
    onTitle: (String) -> Unit,
    onAuthor: (String) -> Unit,
    onIsbn: (String) -> Unit,
    onCover: (String) -> Unit,
    onResult: (IsbnLookupResult) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var choices by remember { mutableStateOf<List<IsbnLookupResult>>(emptyList()) }
    var candidateIndex by remember { mutableStateOf(0) }
    var choiceOpen by remember { mutableStateOf(false) }
    var recognized by remember { mutableStateOf<CoverReading?>(null) }
    var pendingCover by remember { mutableStateOf<ByteArray?>(null) }
    var photoLaunched by remember { mutableStateOf(false) }
    var scannerLaunched by remember { mutableStateOf(false) }

    fun searchByTitle(query: String, person: String) {
        if (loading || query.trim().length < 3) return
        scope.launch {
            loading = true
            notice = ""
            try {
                val options = withContext(Dispatchers.IO) {
                    lookupBooksByTitle(query, person)
                }
                if (options.isEmpty()) {
                    notice = "Nie ma pewnego dopasowania. Tytuł i autora możesz poprawić lub zapisać samodzielnie."
                } else {
                    choices = options
                    candidateIndex = 0
                    choiceOpen = true
                }
            } catch (e: Exception) {
                notice = "Nie udało się wyszukać: " + (e.message ?: "sprawdź internet")
            } finally {
                loading = false
            }
        }
    }

    fun searchByIsbn(code: String) {
        val normalized = code.uppercase().filterNot { it == '-' || it.isWhitespace() }
        if (loading || normalized.isBlank() || !isValidIsbn(normalized)) {
            notice = "Wpisz poprawny ISBN-10 lub ISBN-13."
            return
        }
        scope.launch {
            loading = true
            notice = ""
            try {
                val options = withContext(Dispatchers.IO) { lookupIsbnOptions(normalized) }
                if (options.editions.isEmpty()) {
                    notice = "Nie znaleziono wydania dla tego ISBN. Spróbuj wyszukać tytuł lub zrobić zdjęcie okładki. Numer ISBN pozostanie wpisany."
                } else {
                    choices = options.editions
                    candidateIndex = 0
                    choiceOpen = true
                }
            } catch (e: Exception) {
                notice = "Nie udało się wyszukać: " + (e.message ?: "sprawdź internet")
            } finally {
                loading = false
            }
        }
    }

    fun scanCover(bytes: ByteArray) {
        if (loading) return
        scope.launch {
            loading = true
            notice = ""
            var autoSearchTitle = ""
            try {
                // Saving the photograph is independent of OCR success.
                val storedPhoto = runCatching {
                    withContext(Dispatchers.IO) { saveLibraryImage(bytes) }
                }.getOrNull()
                if (storedPhoto != null) {
                    pendingCover = null
                    onCover(storedPhoto)
                } else pendingCover = bytes
                val text = runCatching {
                    withContext(Dispatchers.Default) {
                        proposeCoverReading(recognizeCoverText(bytes))
                    }
                }.getOrNull()
                recognized = text
                if (text == null || text.title.isBlank()) {
                    notice = if (storedPhoto != null)
                        "Zdjęcie zapisano jako okładkę. Wpisz tytuł ręcznie."
                    else "Nie rozpoznano tytułu. Możesz wpisać go ręcznie i użyć zdjęcia jako okładki."
                } else {
                    if (title.isBlank()) {
                        onTitle(text!!.title)
                        autoSearchTitle = text.title
                    }
                    notice = if (storedPhoto != null)
                        "Zdjęcie zapisane jako okładka. Sprawdź rozpoznany tytuł i wydanie."
                    else "Odczytano tekst z okładki. Wybierz właściwy tytuł."
                }
            } catch (e: Exception) {
                notice = "Nie udało się odczytać tekstu ze zdjęcia: " +
                    (e.message ?: "spróbuj wyraźniejszego zdjęcia")
            } finally {
                loading = false
            }
            if (autoSearchTitle.isNotBlank()) searchByTitle(autoSearchTitle, author)
        }
    }

    val coverEditor = rememberLibraryCoverEditor(
        onEdited = { scanCover(it) },
        onError = { notice = it },
    )
    val picker = rememberLibraryCoverPicker(
        onPicked = coverEditor,
        onError = { notice = it },
    )
    val camera = rememberLibraryCoverCamera(
        onPicked = coverEditor,
        onError = { notice = it },
    )
    val scanner = rememberLibraryIsbnScanner(
        onScanned = { code -> onIsbn(code); searchByIsbn(code) },
        onError = { notice = it },
    )

    LaunchedEffect(startWithScanner) {
        if (startWithScanner && !scannerLaunched) {
            scannerLaunched = true
            scanner?.invoke()
        }
    }

    LaunchedEffect(startWithPhoto) {
        if (startWithPhoto && !photoLaunched) {
            photoLaunched = true
            if (camera != null) camera() else picker()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Znajdź dane", style = MaterialTheme.typography.titleMedium)
        Text(
            "Sprawdź wynik i wybierz właściwe wydanie.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (scanner != null) {
                OutlinedButton(onClick = scanner, enabled = !loading) { Text("Skanuj ISBN") }
            }
            OutlinedButton(
                onClick = { searchByIsbn(isbn) },
                enabled = !loading && isbn.isNotBlank() && isValidIsbn(isbn),
            ) { Text("Szukaj ISBN") }
            if (!isDesktopPlatform()) {
                if (camera != null) {
                    OutlinedButton(onClick = camera, enabled = !loading) { Text("Aparat") }
                }
                OutlinedButton(onClick = picker, enabled = !loading) { Text("Galeria") }
            }
        }
        OutlinedButton(
            onClick = { searchByTitle(title, author) },
            enabled = !loading && title.trim().length >= 3,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Szukaj po tytule") }

        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text("Rozpoznaję lub wyszukuję książkę…", style = MaterialTheme.typography.bodySmall)
        }
        if (notice.isNotBlank()) {
            Text(notice, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        recognized?.let { ocr ->
            Text("Tekst z okładki (dotknij, żeby użyć):", style = MaterialTheme.typography.titleSmall)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ocr.lines.take(12).forEach { line ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            line,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { onTitle(line) }) { Text("Tytuł") }
                        TextButton(onClick = { onAuthor(line) }) { Text("Autor") }
                    }
                }
            }
            if (pendingCover != null) {
                OutlinedButton(
                    onClick = {
                        val bytes = pendingCover ?: return@OutlinedButton
                        scope.launch {
                            try {
                                val reference = withContext(Dispatchers.IO) { saveLibraryImage(bytes) }
                                onCover(reference)
                                pendingCover = null
                                notice = "Zdjęcie będzie okładką tej książki."
                            } catch (e: Exception) {
                                notice = "Nie zapisano zdjęcia: " + (e.message ?: "spróbuj ponownie")
                            }
                        }
                    },
                ) { Text("Użyj tego zdjęcia jako okładki") }
            }
        }
    }

    if (choiceOpen && choices.isNotEmpty()) {
        val item = choices.getOrNull(candidateIndex) ?: choices.first()
        val covers = (item.coverChoices + listOfNotNull(item.coverUrl)).distinct().take(12)
        var coverIndex by remember(candidateIndex) { mutableStateOf(0) }
        AlertDialog(
            onDismissRequest = { choiceOpen = false },
            title = { Text("Wybierz książkę lub wydanie") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Wynik po tytule nie potwierdza wydania. Sprawdź język, okładkę i ISBN przed zapisem.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    choices.forEachIndexed { index, edition ->
                        Row(
                            Modifier.fillMaxWidth().clickable { candidateIndex = index }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = candidateIndex == index,
                                onClick = { candidateIndex = index },
                            )
                            if (edition.coverUrl != null && index < 8) {
                                BookCover(
                                    edition.title,
                                    BookEdition(
                                        id = "edition-choice-$index",
                                        coverUrl = edition.coverUrl,
                                    ),
                                    Modifier.width(43.dp),
                                )
                                Spacer(Modifier.width(7.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(edition.title, maxLines = 2, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    edition.authors.ifBlank { "Autor nieznany" },
                                    style = MaterialTheme.typography.bodySmall, maxLines = 1,
                                )
                                Text(
                                    (if (edition.exactIsbn) "Zgodny ISBN" else "Sprawdź wydanie") +
                                        " · " + (edition.language ?: "język nieznany") +
                                        " · " + edition.source,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    listOfNotNull(
                                        "opis".takeIf { edition.description.isNotBlank() },
                                        "wydawca".takeIf { edition.publisher.isNotBlank() },
                                        "rok".takeIf { edition.publicationYear != null },
                                        "okładka".takeIf { edition.coverUrl != null },
                                    ).joinToString(" · ").ifBlank { "Podstawowe informacje" },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                    Text("Wybrane wydanie", style = MaterialTheme.typography.titleSmall)
                    Text(
                        item.publisher + " " + (item.publicationYear?.toString() ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text("ISBN: " + item.isbn.ifBlank { "niepotwierdzony" }, fontSize = 12.sp)
                    if (covers.isNotEmpty()) {
                        Text("Wybierz okładkę:", style = MaterialTheme.typography.bodySmall)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            covers.forEachIndexed { index, url ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    BookCover(
                                        item.title,
                                        BookEdition(id = "found-cover-$index", coverUrl = url),
                                        Modifier.width(67.dp).clickable { coverIndex = index },
                                    )
                                    RadioButton(
                                        selected = coverIndex == index,
                                        onClick = { coverIndex = index },
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onResult(item.copy(coverUrl = covers.getOrNull(coverIndex) ?: item.coverUrl))
                    choiceOpen = false
                    notice = "Uzupełniono dane. Pola, których katalog nie zna, mogą zostać puste."
                }) { Text("Użyj tych danych") }
            },
            dismissButton = { TextButton(onClick = { choiceOpen = false }) { Text("Anuluj") } },
        )
    }
}
