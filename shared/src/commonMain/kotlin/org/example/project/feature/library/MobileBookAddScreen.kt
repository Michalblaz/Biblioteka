package org.example.project.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.example.project.core.model.BookBinding
import org.example.project.core.model.BookEdition
import org.example.project.core.model.BookFormData
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.EditionFormData
import org.example.project.core.model.isValidIsbn
import org.example.project.core.model.hasValidIsbnChecksum
import org.example.project.core.model.parseBookLabels

internal enum class MobileAddMode { MANUAL, ISBN, COVER }

/**
 * Phone-only, full-screen book editor. All three add routes share one simple
 * confirmation form; advanced book/edition fields are disclosed on demand.
 * The previous dialog remains unchanged for desktop and editing existing books.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileBookAddScreen(
    mode: MobileAddMode,
    defaultWishlist: Boolean,
    onBack: () -> Unit,
    onSave: suspend (BookFormData) -> Boolean,
    onSaved: () -> Unit,
    onBulkScan: () -> Unit,
    existingBooks: List<LibraryBook>,
    onOpenExisting: (String) -> Unit,
    onAddCopy: suspend (String, String) -> Boolean,
    onAddEdition: suspend (String, EditionFormData) -> Boolean,
    modifier: Modifier = Modifier,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf("") }
    var isbn by rememberSaveable { mutableStateOf("") }
    var publisher by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableStateOf("") }
    var series by rememberSaveable { mutableStateOf("") }
    var seriesNumber by rememberSaveable { mutableStateOf("") }
    var genres by rememberSaveable { mutableStateOf("") }
    var tags by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var coverUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var wishlist by rememberSaveable { mutableStateOf(defaultWishlist) }
    var binding by remember { mutableStateOf(BookBinding.UNKNOWN) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var showDiscovery by rememberSaveable { mutableStateOf(mode != MobileAddMode.MANUAL) }
    var discardDialog by remember { mutableStateOf(false) }
    var draftPrompt by remember { mutableStateOf<MobileBookDraft?>(null) }
    var draftReady by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var duplicateMatches by remember { mutableStateOf<List<BookDuplicateMatch>>(emptyList()) }
    var duplicateId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val validIsbn = isValidIsbn(isbn)
    val checksumWarning = isbn.isNotBlank() && validIsbn && !hasValidIsbnChecksum(isbn)
    val validYear = year.isBlank() || year.toIntOrNull()?.let { it in 1450..2100 } == true
    val validSeries = seriesNumber.isBlank() ||
        (series.isNotBlank() && seriesNumber.toIntOrNull()?.let { it in 0..10000 } == true)
    val canSave = title.isNotBlank() && validIsbn && validYear && validSeries

    fun form(): BookFormData = BookFormData(
        title = title.trim(),
        author = author.trim(),
        isbn = isbn.trim(),
        publisher = publisher.trim(),
        publicationYear = year.toIntOrNull(),
        seriesName = series.trim(),
        seriesOrder = seriesNumber.toIntOrNull(),
        genres = parseBookLabels(genres),
        tags = parseBookLabels(tags),
        description = description.trim(),
        binding = binding,
        coverUrl = coverUrl,
        wishlistOnly = wishlist,
    )

    fun draft(): MobileBookDraft = MobileBookDraft(
        title = title, author = author, isbn = isbn, publisher = publisher,
        year = year, series = series, seriesNumber = seriesNumber,
        genres = genres, tags = tags, description = description, coverUrl = coverUrl,
        wishlist = wishlist, binding = binding.name,
    )

    var saveError by remember { mutableStateOf<String?>(null) }

    /** Never discard the draft until the repository has confirmed success. */
    fun finish(action: suspend () -> Boolean) {
        if (submitting) return
        submitting = true
        saveError = null
        scope.launch {
            try {
                if (action()) {
                    runCatching { storeMobileBookDraft(null) }
                    onSaved()
                } else {
                    saveError = "Zapis nie został zakończony. Szkic pozostał na urządzeniu."
                    submitting = false
                }
            } catch (e: Exception) {
                saveError = e.message ?: "Nie udało się zapisać książki."
                submitting = false
            }
        }
    }

    fun save() {
        if (!canSave || submitting) return
        val proposed = form()
        val conflicts = findBookDuplicates(existingBooks, proposed)
        if (conflicts.isNotEmpty()) {
            duplicateMatches = conflicts
            duplicateId = conflicts.first().book.id
        } else finish { onSave(proposed) }
    }

    LaunchedEffect(Unit) {
        val stored = loadMobileBookDraft()
        if (stored != null && (stored.title.isNotBlank() || stored.isbn.isNotBlank() ||
                    stored.author.isNotBlank() || stored.coverUrl != null ||
                    stored.description.isNotBlank())) {
            draftPrompt = stored
        } else {
            draftReady = true
        }
    }

    LaunchedEffect(title, author, isbn, publisher, year, series, seriesNumber,
        genres, tags, description, coverUrl, wishlist, binding, draftReady) {
        if (draftReady && !submitting) {
            delay(600)
            val snapshot = draft()
            if (snapshot.title.isNotBlank() || snapshot.author.isNotBlank() ||
                snapshot.isbn.isNotBlank() || snapshot.coverUrl != null ||
                snapshot.description.isNotBlank() || snapshot.publisher.isNotBlank() ||
                snapshot.series.isNotBlank() || snapshot.genres.isNotBlank() ||
                snapshot.tags.isNotBlank()) {
                if (!submitting) storeMobileBookDraft(snapshot)
            }
        }
    }

    if (draftPrompt != null) {
        val stored = draftPrompt!!
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Wrócić do szkicu?") },
            text = {
                Text("Zachowaliśmy niedokończoną książkę: " +
                    stored.title.ifBlank { stored.isbn.ifBlank { "bez tytułu" } })
            },
            confirmButton = {
                TextButton(onClick = {
                    title = stored.title
                    author = stored.author
                    isbn = stored.isbn
                    publisher = stored.publisher
                    year = stored.year
                    series = stored.series
                    seriesNumber = stored.seriesNumber
                    genres = stored.genres
                    tags = stored.tags
                    description = stored.description
                    coverUrl = stored.coverUrl
                    wishlist = stored.wishlist
                    binding = BookBinding.entries.firstOrNull { it.name == stored.binding }
                        ?: BookBinding.UNKNOWN
                    draftPrompt = null
                    draftReady = true
                }) { Text("Przywróć") }
            },
            dismissButton = {
                TextButton(onClick = {
                    draftPrompt = null
                    scope.launch { storeMobileBookDraft(null); draftReady = true }
                }) { Text("Nowa książka") }
            },
        )
    }

    if (duplicateMatches.isNotEmpty()) {
        val chosen = duplicateMatches.firstOrNull { it.book.id == duplicateId }
            ?: duplicateMatches.first()
        AlertDialog(
            onDismissRequest = { if (!submitting) duplicateMatches = emptyList() },
            title = { Text("Ta książka może już być w bibliotece") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Sprawdź, czy to ten sam tytuł lub wydanie.",
                        style = MaterialTheme.typography.bodySmall)
                    duplicateMatches.forEach { match ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = match.book.id == chosen.book.id,
                                onClick = { duplicateId = match.book.id },
                            )
                            Column {
                                Text(match.book.title, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (match.exactIsbn) "Ten sam ISBN" else "Podobny tytuł",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                    if (!wishlist && chosen.exactIsbn && chosen.editionId != null) {
                        Button(onClick = {
                            val id = chosen.book.id
                            val edition = chosen.editionId
                            finish { onAddCopy(id, edition) }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text("Dodaj egzemplarz")
                        }
                    }
                    if (!wishlist && !chosen.exactIsbn && form().isbn.isNotBlank()) {
                        OutlinedButton(onClick = {
                            val data = form()
                            val id = chosen.book.id
                            finish {
                                onAddEdition(id, EditionFormData(
                                    isbn = data.isbn, publisher = data.publisher,
                                    publicationYear = data.publicationYear, binding = data.binding,
                                    coverUrl = data.coverUrl,
                                ))
                            }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text("Dodaj wydanie")
                        }
                    }
                    TextButton(onClick = {
                        val id = chosen.book.id
                        duplicateMatches = emptyList()
                        onOpenExisting(id)
                    }, enabled = !submitting, modifier = Modifier.fillMaxWidth()) { Text("Otwórz istniejącą") }
                }
            },
            confirmButton = {
                TextButton(enabled = !submitting, onClick = {
                    duplicateMatches = emptyList()
                    finish { onSave(form()) }
                }) { Text("Zapisz osobno") }
            },
            dismissButton = {
                TextButton(enabled = !submitting,
                    onClick = { duplicateMatches = emptyList() }) { Text("Wróć") }
            },
        )
    }

    val hasDraft = listOf(
        title, author, isbn, publisher, year, series, seriesNumber, genres, tags, description,
    ).any(String::isNotBlank) || coverUrl != null
    val requestBack: () -> Unit = {
        if (!submitting) {
            if (hasDraft) discardDialog = true else onBack()
        }
    }
    LibraryBackHandler(enabled = true, onBack = requestBack)

    if (discardDialog) {
        AlertDialog(
            onDismissRequest = { discardDialog = false },
            title = { Text("Zachować szkic?") },
            text = { Text("Możesz wrócić do niedokończonej książki później.") },
            confirmButton = {
                TextButton(onClick = {
                    discardDialog = false
                    scope.launch { storeMobileBookDraft(draft()); onBack() }
                }) { Text("Zachowaj") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { discardDialog = false }) {
                        Text("Kontynuuj")
                    }
                    TextButton(onClick = {
                        discardDialog = false
                        scope.launch { storeMobileBookDraft(null); onBack() }
                    }) { Text("Odrzuć") }
                }
            },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Dodaj książkę", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = requestBack, enabled = !submitting) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "Wróć bez zapisu")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
            ) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Button(
                        onClick = ::save,
                        enabled = canSave && !submitting && draftPrompt == null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Icon(Icons.Outlined.MenuBook, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (wishlist) "Dodaj do życzeń" else "Zapisz książkę")
                    }
                    if (!validIsbn || !validYear || !validSeries) {
                        Text(
                            "Sprawdź ISBN, rok lub numer tomu.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    saveError?.let { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (submitting) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    when (mode) {
                        MobileAddMode.MANUAL -> "Wystarczy tytuł. Resztę możesz dodać później."
                        MobileAddMode.ISBN -> "Zeskanuj kod i wybierz wydanie."
                        MobileAddMode.COVER -> "Rozpoznaj tytuł ze zdjęcia okładki."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // The camera/scanner launches as soon as this screen is ready.
            // If the network fails the same form still permits a title-only save.
            if (mode != MobileAddMode.MANUAL) {
                item {
                    DiscoveryCard {
                        BookDiscoveryAssist(
                            title = title,
                            author = author,
                            isbn = isbn,
                            startWithPhoto = mode == MobileAddMode.COVER,
                            startWithScanner = mode == MobileAddMode.ISBN,
                            onTitle = { title = it },
                            onAuthor = { author = it },
                            onIsbn = { isbn = it },
                            onCover = { coverUrl = it },
                            onResult = { result ->
                                title = result.title
                                if (result.authors.isNotBlank() && author.isBlank()) {
                                    author = result.authors
                                }
                                if (isbn.isBlank() && result.exactIsbn) isbn = result.isbn
                                if (publisher.isBlank()) publisher = result.publisher
                                if (year.isBlank()) year = result.publicationYear?.toString().orEmpty()
                                if (series.isBlank()) series = result.seriesName.orEmpty()
                                if (seriesNumber.isBlank()) {
                                    seriesNumber = result.seriesOrder?.toString().orEmpty()
                                }
                                if (description.isBlank()) description = result.description
                                if (coverUrl == null) coverUrl = result.coverUrl
                            },
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Podstawowe dane", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Tytuł *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    )
                    OutlinedTextField(
                        value = author,
                        onValueChange = { author = it },
                        label = { Text("Autor") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    )
                    OutlinedTextField(
                        value = isbn,
                        onValueChange = { isbn = it },
                        label = { Text("ISBN (opcjonalnie)") },
                        singleLine = true,
                        isError = !validIsbn,
                        supportingText = {
                            if (!validIsbn) Text("ISBN ma 10 lub 13 znaków.")
                            else if (checksumWarning) {
                                Text("Sprawdź cyfrę kontrolną ISBN. Możesz zapisać ręcznie.")
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    )
                    FilterChip(
                        selected = wishlist,
                        onClick = { wishlist = !wishlist },
                        label = { Text("Lista życzeń · bez egzemplarza") },
                    )
                }
            }

            if (mode == MobileAddMode.MANUAL) {
                item {
                    OutlinedCard(
                        onClick = { showDiscovery = !showDiscovery },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Uzupełnij automatycznie", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "ISBN, zdjęcie lub katalog",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                if (showDiscovery) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (showDiscovery) "Zwiń" else "Rozwiń",
                            )
                        }
                    }
                }
                item {
                    AnimatedVisibility(
                        visible = showDiscovery,
                        enter = expandVertically(tween(230)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(190)) + fadeOut(tween(120)),
                    ) {
                        DiscoveryCard {
                            BookDiscoveryAssist(
                                title = title,
                                author = author,
                                isbn = isbn,
                                onTitle = { title = it },
                                onAuthor = { author = it },
                                onIsbn = { isbn = it },
                                onCover = { coverUrl = it },
                                onResult = { result ->
                                    title = result.title
                                    if (result.authors.isNotBlank() && author.isBlank()) author = result.authors
                                    if (isbn.isBlank() && result.exactIsbn) isbn = result.isbn
                                    if (publisher.isBlank()) publisher = result.publisher
                                    if (year.isBlank()) year = result.publicationYear?.toString().orEmpty()
                                    if (series.isBlank()) series = result.seriesName.orEmpty()
                                    if (seriesNumber.isBlank()) {
                                        seriesNumber = result.seriesOrder?.toString().orEmpty()
                                    }
                                    if (description.isBlank()) description = result.description
                                    if (coverUrl == null) coverUrl = result.coverUrl
                                },
                            )
                        }
                    }
                }
            }

            item {
                DiscoveryCard {
                    CoverPickerSection(
                        title = title,
                        author = author,
                        isbn = isbn,
                        coverUrl = coverUrl,
                        onCoverChanged = { coverUrl = it },
                        autoSuggest = true,
                    )
                }
            }

            item {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { advanced = !advanced },
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Więcej szczegółów", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Seria, wydanie, gatunki i notatki",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            if (advanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (advanced) "Zwiń" else "Rozwiń",
                        )
                    }
                }
            }

            item {
                AnimatedVisibility(
                    visible = advanced,
                    enter = expandVertically(animationSpec = tween(230)) + fadeIn(tween(180)),
                    exit = shrinkVertically(animationSpec = tween(190)) + fadeOut(tween(120)),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = publisher, onValueChange = { publisher = it },
                            label = { Text("Wydawnictwo") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = year, onValueChange = { year = it },
                            label = { Text("Rok wydania") }, singleLine = true,
                            isError = !validYear,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = series, onValueChange = { series = it },
                            label = { Text("Seria") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = seriesNumber, onValueChange = { seriesNumber = it },
                            label = { Text("Numer tomu") }, singleLine = true, isError = !validSeries,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = genres, onValueChange = { genres = it },
                            label = { Text("Gatunki, oddzielone przecinkami") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                        )
                        OutlinedTextField(
                            value = tags, onValueChange = { tags = it },
                            label = { Text("Tagi, oddzielone przecinkami") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                        )
                        OutlinedTextField(
                            value = description, onValueChange = { description = it },
                            label = { Text("Opis lub notatki") },
                            minLines = 2, maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text("Oprawa", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BookBinding.entries.forEach { option ->
                                FilterChip(
                                    selected = binding == option,
                                    onClick = { binding = option },
                                    label = { Text(when (option) {
                                        BookBinding.HARD -> "Twarda"
                                        BookBinding.SOFT -> "Miękka"
                                        BookBinding.EBOOK -> "E-book"
                                        BookBinding.UNKNOWN -> "Nieznana"
                                    }) },
                                )
                            }
                        }
                    }
                }
            }

            if (mode == MobileAddMode.ISBN) {
                item {
                    TextButton(onClick = onBulkScan) {
                        Text("Skanuj wiele ISBN")
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveryCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}
