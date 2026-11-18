package org.example.project.feature.library

import androidx.compose.foundation.Image
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.project.core.designsystem.LibraryColors
import org.example.project.core.settings.LibraryAppearance
import org.example.project.core.database.LibraryRepository
import org.example.project.core.settings.LocalLibraryAppearance
import org.example.project.core.settings.isDesktopPlatform
import org.example.project.core.catalog.IsbnLookupResult
import org.example.project.core.catalog.IsbnLookupOptions
import org.example.project.core.catalog.lookupIsbnOptions
import org.example.project.core.catalog.lookupBooksByTitle
import org.example.project.core.catalog.lookupIsbn
import org.example.project.core.media.readLibraryImage
import org.example.project.core.media.saveLibraryImage
import org.example.project.core.media.rememberLibraryCoverPicker
import org.example.project.core.media.rememberLibraryCoverCamera
import org.example.project.core.media.rememberLibraryIsbnScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.painterResource
import org.example.project.resources.Res
import org.example.project.resources.biblioteka_icon
import org.example.project.core.model.BookBinding
import org.example.project.core.model.BookEdition
import org.example.project.core.model.BookFormData
import org.example.project.core.model.EditionFormData
import org.example.project.core.model.isValidIsbn
import org.example.project.core.model.CoverStyle
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.CopyOwnership
import org.example.project.core.model.BookCollection
import org.example.project.core.model.formatLoanDate
import org.example.project.core.model.BookTracking
import org.example.project.core.model.ReadingStatus
import org.example.project.core.model.parseBookLabels
import org.example.project.core.model.formatBookLabels

private enum class CatalogSection { ALL, WISHLIST, READING, LOANS, SERIES, COLLECTIONS, REVIEW, SHELF, STATS, SETTINGS }
private enum class CatalogSort { TITLE, AUTHOR, COPIES }
@Composable
fun LibraryScreen(
    books: List<LibraryBook>,
    collections: List<BookCollection>,
    repository: LibraryRepository,
    appearance: LibraryAppearance,
    onUpdateAppearance: (LibraryAppearance) -> Unit,
    autoSyncStatus: String,
    lastSuccessfulSyncAt: Long,
    pendingLocalChanges: Boolean,
    onLocalEdit: () -> Unit,
    hostSupported: Boolean,
    hostStatus: String,
    hostActive: Boolean,
    onSyncNow: () -> Unit,
    openBookId: String?,
    onOpenBook: (String) -> Unit,
    onOpenSync: () -> Unit,
    onBack: () -> Unit,
    onMakeCoverPrimary: (String, String) -> Unit,
    onUpdateTracking: (String, BookTracking) -> Unit,
    onAddCollection: (String, String) -> Unit,
    onUpdateCollection: (String, String, String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onSetBookCollections: (String, Set<String>) -> Unit,
    onLendCopy: (String, String, String, Int?, String) -> Unit,
    onReturnLoan: (String, String) -> Unit,
    onAddBook: (BookFormData) -> Unit,
    onAddBookConfirmed: suspend (BookFormData) -> Boolean,
    onUpdateBook: (String, BookFormData) -> Unit,
    onAcceptMetadataSuggestion: suspend (String, IsbnLookupResult) -> Boolean,
    onDeleteBook: (String) -> Unit,
    onAddEdition: (String, EditionFormData) -> Unit,
    onAddEditionConfirmed: suspend (String, EditionFormData) -> Boolean,
    onUpdateEdition: (String, String, EditionFormData) -> Unit,
    onDeleteEdition: (String, String) -> Unit,
    onAddCopy: (String, String) -> Unit,
    onAddCopyConfirmed: suspend (String, String) -> Boolean,
    onDeleteCopy: (String, String) -> Unit,
) {
    var section by remember { mutableStateOf(CatalogSection.ALL) }
    val mobileStateHolder = rememberSaveableStateHolder()
    BoxWithConstraints(Modifier.fillMaxSize().background(LibraryColors.Ink)) {
        if (appearance.backgroundRef != null) {
            UserAppearanceImage(
                appearance.backgroundRef,
                "Własne tło aplikacji",
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(
                    alpha = appearance.backgroundDim / 100f
                ))
            )
        }
        val desktop = isDesktopPlatform() && maxWidth >= 780.dp
        Row(Modifier.fillMaxSize()) {
            if (desktop) {
                LibrarySidebar(section = section, onSection = { section = it }, onOpenSync = onOpenSync)
            }
            val currentBook = books.firstOrNull { it.id == openBookId }
            if (!isDesktopPlatform() && currentBook != null) {
                LibraryBackHandler(enabled = true, onBack = onBack)
            }
            if (currentBook != null) {
                BookDetails(
                    book = currentBook,
                    collections = collections,
                    relatedBooks = books.filter {
                        it.id != currentBook.id &&
                            !it.seriesName.isNullOrBlank() &&
                            it.seriesName.equals(currentBook.seriesName, ignoreCase = true)
                    }.sortedWith(compareBy<LibraryBook> { it.seriesOrder ?: Int.MAX_VALUE }
                        .thenBy { it.title.lowercase() }),
                    onOpenRelatedBook = onOpenBook,
                    onChangeBookCollections = { ids -> onSetBookCollections(currentBook.id, ids) },
                    desktop = desktop,
                    onBack = onBack,
                    onMakePrimary = { onMakeCoverPrimary(currentBook.id, it) },
                    onUpdateTracking = { onUpdateTracking(currentBook.id, it) },
                    onLendCopy = { copyId, borrower, days, note ->
                        onLendCopy(currentBook.id, copyId, borrower, days, note)
                    },
                    onReturnLoan = { loanId -> onReturnLoan(currentBook.id, loanId) },
                    onUpdateBook = { changes -> onUpdateBook(currentBook.id, changes) },
                    onDeleteBook = { onDeleteBook(currentBook.id); onBack() },
                    onAddEdition = { changes -> onAddEdition(currentBook.id, changes) },
                    onUpdateEdition = { editionId, changes -> onUpdateEdition(currentBook.id, editionId, changes) },
                    onDeleteEdition = { editionId -> onDeleteEdition(currentBook.id, editionId) },
                    onAddCopy = { editionId -> onAddCopy(currentBook.id, editionId) },
                    onDeleteCopy = { copyId -> onDeleteCopy(currentBook.id, copyId) },
                    modifier = Modifier.weight(1f),
                )
            } else if (!isDesktopPlatform()) {
                mobileStateHolder.SaveableStateProvider("mobile-library") {
                    MobileLibraryOverview(
                        books = books,
                        collections = collections,
                        repository = repository,
                        appearance = appearance,
                        onUpdateAppearance = onUpdateAppearance,
                        autoSyncStatus = autoSyncStatus,
                        lastSuccessfulSyncAt = lastSuccessfulSyncAt,
                        pendingLocalChanges = pendingLocalChanges,
                        onLocalEdit = onLocalEdit,
                        hostSupported = hostSupported,
                        hostStatus = hostStatus,
                        hostActive = hostActive,
                        onSyncNow = onSyncNow,
                        onAddCollection = onAddCollection,
                        onUpdateCollection = onUpdateCollection,
                        onDeleteCollection = onDeleteCollection,
                        onOpenSync = onOpenSync,
                        onOpenBook = onOpenBook,
                        onAddBook = onAddBook,
                        onAddBookConfirmed = onAddBookConfirmed,
                        onUpdateBook = onUpdateBook,
                        onAcceptMetadataSuggestion = onAcceptMetadataSuggestion,
                        onAddCopy = onAddCopy,
                        onAddCopyConfirmed = onAddCopyConfirmed,
                        onAddEdition = onAddEdition,
                        onAddEditionConfirmed = onAddEditionConfirmed,
                        onLendCopy = onLendCopy,
                        onReturnLoan = onReturnLoan,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                LibraryOverview(
                    books = books,
                    collections = collections,
                    repository = repository,
                    appearance = appearance,
                    onUpdateAppearance = onUpdateAppearance,
                    autoSyncStatus = autoSyncStatus,
                    lastSuccessfulSyncAt = lastSuccessfulSyncAt,
                    hostSupported = hostSupported,
                    hostStatus = hostStatus,
                    hostActive = hostActive,
                    onSyncNow = onSyncNow,
                    onAddCollection = onAddCollection,
                    onUpdateCollection = onUpdateCollection,
                    onDeleteCollection = onDeleteCollection,
                    desktop = desktop,
                    section = section,
                    onSection = { section = it },
                    onOpenBook = onOpenBook,
                    onAddBook = onAddBook,
                    onAcceptMetadataSuggestion = onAcceptMetadataSuggestion,
                    onOpenSync = onOpenSync,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LibrarySidebar(
    section: CatalogSection,
    onSection: (CatalogSection) -> Unit,
    onOpenSync: () -> Unit,
) {
    Column(
        Modifier.fillMaxHeight().width(222.dp).background(LibraryColors.Panel.copy(alpha = 0.96f)).padding(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val emblem = LocalLibraryAppearance.current.emblemRef
            if (emblem != null) {
                UserAppearanceImage(
                    emblem, "Ikona Biblioteki",
                    Modifier.size(31.dp).clip(RoundedCornerShape(7.dp)),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Image(
                    painter = painterResource(Res.drawable.biblioteka_icon),
                    contentDescription = "Ikona Biblioteki",
                    modifier = Modifier.size(31.dp).clip(RoundedCornerShape(7.dp)),
                    contentScale = ContentScale.Fit,
                )
            }
            Text(LocalLibraryAppearance.current.libraryName.ifBlank { "Biblioteka" },
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleLarge,
                color = LibraryColors.Brass)
        }
        Spacer(Modifier.height(32.dp))
        listOf(
            CatalogSection.ALL to "▦  Moja biblioteka",
            CatalogSection.WISHLIST to "☆  Lista życzeń",
            CatalogSection.READING to "◷  Aktualnie czytam",
            CatalogSection.LOANS to "⇄  Wypożyczenia",
            CatalogSection.SERIES to "▤  Serie książkowe",
            CatalogSection.COLLECTIONS to "▥  Kolekcje i półki",
            CatalogSection.REVIEW to "⌕  Porządkowanie",
            CatalogSection.SHELF to "▤  Wirtualny regał",
            CatalogSection.STATS to "▥  Statystyki",
            CatalogSection.SETTINGS to "⚙  Ustawienia",
        ).forEach { (value, label) ->
            Text(
                label,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (section == value) LibraryColors.Elevated else Color.Transparent)
                    .clickable { onSection(value) }.padding(13.dp),
                color = if (section == value) LibraryColors.Brass else LibraryColors.Paper,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.weight(1f))
        OutlinedButton(onClick = onOpenSync) { Text("⇄ Synchronizacja LAN") }
    }
}

@Composable
private fun LibraryOverview(
    books: List<LibraryBook>,
    onOpenSync: () -> Unit,
    collections: List<BookCollection>,
    repository: LibraryRepository,
    appearance: LibraryAppearance,
    onUpdateAppearance: (LibraryAppearance) -> Unit,
    autoSyncStatus: String,
    lastSuccessfulSyncAt: Long,
    hostSupported: Boolean,
    hostStatus: String,
    hostActive: Boolean,
    onSyncNow: () -> Unit,
    onAddCollection: (String, String) -> Unit,
    onUpdateCollection: (String, String, String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    desktop: Boolean,
    section: CatalogSection,
    onSection: (CatalogSection) -> Unit,
    onOpenBook: (String) -> Unit,
    onAddBook: (BookFormData) -> Unit,
    onAcceptMetadataSuggestion: suspend (String, IsbnLookupResult) -> Boolean,
    modifier: Modifier = Modifier,
) {
    var sort by remember { mutableStateOf(CatalogSort.TITLE) }
    var chosenSeries by remember { mutableStateOf<String?>(null) }
    var chosenCollectionId by remember { mutableStateOf<String?>(null) }
    var chosenGenre by remember { mutableStateOf<String?>(null) }
    var chosenTag by remember { mutableStateOf<String?>(null) }
    val seriesNames = books.mapNotNull { it.seriesName?.trim()?.takeIf(String::isNotEmpty) }
        .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    var search by remember { mutableStateOf("") }
    var addingBook by remember { mutableStateOf(false) }
    var batchOpen by remember { mutableStateOf(false) }
    if (batchOpen) {
        BatchScanDialog(
            alreadyOwned = books.flatMap { it.editions }
                .mapNotNull { it.isbn13?.let(::canonicalBatchIsbn) }.toSet(),
            onDismiss = { batchOpen = false },
            onImport = { forms -> forms.forEach(onAddBook) },
        )
    }
    if (addingBook) {
        BookEditorDialog(
            initial = null,
            defaultWishlist = section == CatalogSection.WISHLIST,
            onDismiss = { addingBook = false },
            onSave = {
                onAddBook(it)
                addingBook = false
            },
        )
    }
    val visible = books.filter { book ->
        val matchesSection = when (section) {
            CatalogSection.ALL -> true
            CatalogSection.WISHLIST -> book.tracking.isWishlisted
            CatalogSection.READING -> book.tracking.readingStatus == ReadingStatus.READING
            CatalogSection.LOANS -> book.activeLoans.isNotEmpty() ||
                book.copies.any { it.ownership == CopyOwnership.BORROWED }
            CatalogSection.SERIES -> !book.seriesName.isNullOrBlank() &&
                (chosenSeries == null || book.seriesName.equals(chosenSeries, ignoreCase = true))
            CatalogSection.SETTINGS, CatalogSection.SHELF, CatalogSection.STATS, CatalogSection.REVIEW -> false
            CatalogSection.COLLECTIONS -> if (chosenCollectionId == null) {
                book.collectionIds.isNotEmpty()
            } else chosenCollectionId in book.collectionIds
        }
        val q = search.trim()
        val matchesText = q.isEmpty() ||
            book.title.contains(q, ignoreCase = true) ||
            book.authors.any { it.contains(q, ignoreCase = true) } ||
            book.seriesName?.contains(q, ignoreCase = true) == true ||
            book.genres.any { it.contains(q, ignoreCase = true) } ||
            book.tags.any { it.contains(q, ignoreCase = true) } ||
            book.editions.any { edition ->
                edition.isbn13?.contains(q, ignoreCase = true) == true ||
                    edition.publisher?.contains(q, ignoreCase = true) == true
            }
        val filteredSection = section == CatalogSection.ALL ||
            section == CatalogSection.COLLECTIONS || section == CatalogSection.SERIES
        matchesSection && matchesText &&
            (!filteredSection || chosenGenre == null ||
                book.genres.any { it.equals(chosenGenre, true) }) &&
            (!filteredSection || chosenTag == null ||
                book.tags.any { it.equals(chosenTag, true) })
    }.let { found ->
        when {
            section == CatalogSection.SERIES -> found.sortedWith(
                compareBy<LibraryBook> { it.seriesName?.lowercase().orEmpty() }
                    .thenBy { it.seriesOrder ?: Int.MAX_VALUE }
                    .thenBy { it.title.lowercase() }
            )
            sort == CatalogSort.TITLE -> found.sortedBy { it.title.lowercase() }
            sort == CatalogSort.AUTHOR -> found.sortedBy { it.authors.firstOrNull()?.lowercase().orEmpty() }
            else -> found.sortedWith(
                compareByDescending<LibraryBook> { it.ownedCopyCount }.thenBy { it.title.lowercase() }
            )
        }
    }

    Column(modifier.fillMaxSize().padding(if (desktop) 28.dp else 16.dp)) {
        if (section == CatalogSection.SHELF || section == CatalogSection.STATS || section == CatalogSection.REVIEW) {
            if (!desktop) {
                OutlinedButton(onClick = { onSection(CatalogSection.ALL) }) {
                    Text("← Wróć do biblioteki")
                }
            }
            Spacer(Modifier.height(8.dp))
            when (section) {
                CatalogSection.SHELF -> VirtualBookcaseView(
                    books, collections, onOpenBook, Modifier.weight(1f),
                )
                CatalogSection.REVIEW -> LibraryQualityPanel(
                    books, onOpenBook, onAcceptMetadataSuggestion, Modifier.weight(1f),
                )
                else -> LibraryStatsView(books, Modifier.weight(1f))
            }
            return@Column
        }
        if (section == CatalogSection.SETTINGS) {
            if (!desktop) {
                OutlinedButton(onClick = { onSection(CatalogSection.ALL) }) {
                    Text("← Wróć do biblioteki")
                }
                Spacer(Modifier.height(10.dp))
            }
            Text("Ustawienia", style = MaterialTheme.typography.headlineMedium,
                color = LibraryColors.Paper)
            Spacer(Modifier.height(12.dp))
            AppearanceSettingsPanel(
                appearance = appearance,
                repository = repository,
                onChange = onUpdateAppearance,
                syncStatus = autoSyncStatus,
                lastSuccessfulSyncAt = lastSuccessfulSyncAt,
                hostSupported = hostSupported,
                hostStatus = hostStatus,
                hostActive = hostActive,
                onSyncNow = onSyncNow,
                modifier = Modifier.weight(1f),
            )
            return@Column
        }
        Text(
            when (section) {
                CatalogSection.ALL -> appearance.libraryName.ifBlank { "Moja biblioteka" }
                CatalogSection.WISHLIST -> "Lista życzeń"
                CatalogSection.READING -> "Aktualnie czytam"
                CatalogSection.LOANS -> "Wypożyczenia"
                CatalogSection.SERIES -> "Serie książkowe"
                CatalogSection.COLLECTIONS -> "Moje kolekcje"
                CatalogSection.REVIEW -> "Porządkowanie biblioteki"
                CatalogSection.SHELF -> "Wirtualny regał"
                CatalogSection.STATS -> "Statystyki"
                CatalogSection.SETTINGS -> "Ustawienia"
            },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = LibraryColors.Paper,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LibraryStatistic("Książki", books.size.toString(), Modifier.weight(1f))
            LibraryStatistic("Egzemplarze", books.sumOf { it.ownedCopyCount }.toString(), Modifier.weight(1f))
            if (desktop) {
                LibraryStatistic("Wydania", books.sumOf { it.editions.size }.toString(), Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(12.dp))
        if (!desktop) {
            OutlinedButton(onClick = onOpenSync) { Text("⇄ Synchronizacja LAN") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { addingBook = true }) {
                Text(if (section == CatalogSection.WISHLIST) "+ Dodaj do życzeń" else "+ Dodaj książkę")
            }
            OutlinedButton(onClick = { batchOpen = true }) {
                Text("Skanuj wiele ISBN")
            }
        }
        if (!desktop) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    CatalogSection.ALL to "Wszystkie",
                    CatalogSection.WISHLIST to "Życzenia",
                    CatalogSection.READING to "Czytam",
                    CatalogSection.LOANS to "Pożyczone",
                    CatalogSection.SERIES to "Serie",
                    CatalogSection.COLLECTIONS to "Półki",
            CatalogSection.REVIEW to "Porządkuj",
                    CatalogSection.SHELF to "Regał",
                    CatalogSection.STATS to "Statystyki",
                    CatalogSection.SETTINGS to "Ustawienia",
                ).forEach { (value, label) ->
                    FilterChip(selected = section == value, onClick = { onSection(value) },
                        label = { Text(label) })
                }
            }
        }
        if (section == CatalogSection.COLLECTIONS) {
            Spacer(Modifier.height(12.dp))
            CollectionsManager(
                collections = collections,
                books = books,
                onAdd = onAddCollection,
                onUpdate = onUpdateCollection,
                onDelete = onDeleteCollection,
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = chosenCollectionId == null,
                    onClick = { chosenCollectionId = null }, label = { Text("Wszystkie półki") })
                collections.forEach { shelf ->
                    FilterChip(selected = chosenCollectionId == shelf.id,
                        onClick = { chosenCollectionId = shelf.id }, label = { Text(shelf.name) })
                }
            }
        }
        if (section == CatalogSection.SERIES) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = chosenSeries == null,
                    onClick = { chosenSeries = null }, label = { Text("Wszystkie serie") })
                seriesNames.forEach { name ->
                    FilterChip(
                        selected = chosenSeries.equals(name, ignoreCase = true),
                        onClick = { chosenSeries = name }, label = { Text(name) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SeriesProgressPanel(
                books = books,
                chosenSeries = chosenSeries,
                seriesTotals = appearance.seriesTotals,
                onSetTotal = { name, count ->
                    val key = seriesKey(name)
                    val revised = appearance.seriesTotals.toMutableMap()
                    if (count == null) revised.remove(key) else revised[key] = count
                    onUpdateAppearance(appearance.copy(seriesTotals = revised))
                },
            )
        }
        val availableGenres = books.flatMap { it.genres }.distinctBy { it.lowercase() }.sorted()
        val availableTags = books.flatMap { it.tags }.distinctBy { it.lowercase() }.sorted()
        if (section == CatalogSection.ALL || section == CatalogSection.COLLECTIONS ||
            section == CatalogSection.SERIES) {
            if (availableGenres.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = chosenGenre == null, onClick = { chosenGenre = null },
                        label = { Text("Wszystkie gatunki") })
                    availableGenres.forEach { genre ->
                        FilterChip(selected = chosenGenre.equals(genre, ignoreCase = true),
                            onClick = { chosenGenre = genre }, label = { Text(genre) })
                    }
                }
            }
            if (availableTags.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = chosenTag == null, onClick = { chosenTag = null },
                        label = { Text("Wszystkie tagi") })
                    availableTags.forEach { tag ->
                        FilterChip(selected = chosenTag.equals(tag, ignoreCase = true),
                            onClick = { chosenTag = tag }, label = { Text(tag) })
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Szukaj po tytule, autorze, ISBN, gatunku lub tagu") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                CatalogSort.TITLE to "Tytuł",
                CatalogSort.AUTHOR to "Autor",
                CatalogSort.COPIES to "Najwięcej egz.",
            ).forEach { (value, label) ->
                FilterChip(selected = sort == value, onClick = { sort = value },
                    label = { Text(label) })
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Pozycje (" + visible.size + ")",
            style = MaterialTheme.typography.titleMedium,
            color = LibraryColors.Paper,
        )
        Spacer(Modifier.height(10.dp))
        if (visible.isEmpty()) {
            Text(
                if (books.isEmpty()) "Dodaj pierwszą książkę." else "Brak książek w tej sekcji.",
                color = LibraryColors.Muted,
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (desktop) 176.dp else 148.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 22.dp),
            ) {
                items(visible, key = { it.id }) { book ->
                    LibraryBookCard(book = book, onClick = { onOpenBook(book.id) })
                }
            }
        }
    }
}

@Composable
private fun LibraryStatistic(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(13.dp))
            .background(LibraryColors.Panel).padding(15.dp),
    ) {
        Text(label, color = LibraryColors.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = LibraryColors.Brass, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LibraryBookCard(book: LibraryBook, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(LibraryColors.Panel).clickable(onClick = onClick).padding(11.dp),
    ) {
        val cover = book.primaryEdition
        if (cover != null) {
            BookCover(
                title = book.title,
                edition = cover,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            book.title,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = LibraryColors.Paper,
            fontSize = 13.sp,
        )
        Text(
            book.authors.joinToString(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = LibraryColors.Muted,
            fontSize = 11.sp,
        )
        if (!book.seriesName.isNullOrBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                book.seriesName + (book.seriesOrder?.let { " • Tom $it" } ?: ""),
                color = LibraryColors.Brass, fontSize = 11.sp,
            )
        }
        if (book.activeLoans.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            Text(
                book.activeLoans.joinToString(" • ") { loan ->
                    "⇄ " + loan.borrower +
                        (loan.dueAtMillis?.let { " · do " + formatLoanDate(it) } ?: "")
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = LibraryColors.Brass,
                fontSize = 11.sp,
            )
        }
        val incoming = book.copies.filter { it.ownership == CopyOwnership.BORROWED }
        if (incoming.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            Text(
                "↙ Pożyczone od innych" + incoming.firstNotNullOfOrNull { it.location }
                    .orEmpty().removePrefix("Od: ").takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = LibraryColors.Brass,
                fontSize = 11.sp,
            )
        }
        if (book.tracking.isWishlisted || book.tracking.readingStatus != ReadingStatus.UNREAD) {
            Spacer(Modifier.height(5.dp))
            Text(
                listOfNotNull(
                    if (book.tracking.isWishlisted) "☆ Życzenia" else null,
                    when (book.tracking.readingStatus) {
                        ReadingStatus.UNREAD -> null
                        ReadingStatus.READING -> "◷ Czytam " +
                            (book.tracking.progressPercent?.let { "$it%" } ?: "")
                        ReadingStatus.FINISHED -> "✓ Przeczytana"
                        ReadingStatus.ABANDONED -> "Odłożona"
                    },
                ).joinToString(" • "),
                color = LibraryColors.Brass,
                fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            book.editions.size.toString() + " wyd. • " + book.ownedCopyCount + " egz.",
            color = LibraryColors.Brass,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun BookDetails(
    book: LibraryBook,
    collections: List<BookCollection>,
    relatedBooks: List<LibraryBook>,
    onOpenRelatedBook: (String) -> Unit,
    onChangeBookCollections: (Set<String>) -> Unit,
    desktop: Boolean,
    onBack: () -> Unit,
    onMakePrimary: (String) -> Unit,
    onUpdateTracking: (BookTracking) -> Unit,
    onLendCopy: (String, String, Int?, String) -> Unit,
    onReturnLoan: (String) -> Unit,
    onUpdateBook: (BookFormData) -> Unit,
    onDeleteBook: () -> Unit,
    onAddEdition: (EditionFormData) -> Unit,
    onUpdateEdition: (String, EditionFormData) -> Unit,
    onDeleteEdition: (String) -> Unit,
    onAddCopy: (String) -> Unit,
    onDeleteCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var addingEdition by remember(book.id) { mutableStateOf(false) }
    var editingBook by remember(book.id) { mutableStateOf(false) }
    var deletingBook by remember(book.id) { mutableStateOf(false) }
    var editingEditionId by remember(book.id) { mutableStateOf<String?>(null) }
    var deletingEditionId by remember(book.id) { mutableStateOf<String?>(null) }
    var deletingCopyId by remember(book.id) { mutableStateOf<String?>(null) }
    val coverScope = rememberCoroutineScope()
    var pendingCoverEdition by remember(book.id) { mutableStateOf<String?>(null) }
    var savingCover by remember(book.id) { mutableStateOf(false) }
    var coverMessage by remember(book.id) { mutableStateOf<String?>(null) }
    val saveChosenCover: (ByteArray) -> Unit = { bytes ->
        val editionId = pendingCoverEdition
        val chosenEdition = book.editions.firstOrNull { it.id == editionId }
        if (chosenEdition != null) {
            coverScope.launch {
                savingCover = true
                coverMessage = null
                try {
                    // Confirm that the file really is an image before copying it.
                    withContext(Dispatchers.Default) { bytes.decodeToImageBitmap() }
                    val ref = withContext(Dispatchers.IO) { saveLibraryImage(bytes) }
                    onUpdateEdition(
                        chosenEdition.id,
                        EditionFormData(
                            publisher = chosenEdition.publisher.orEmpty(),
                            isbn = chosenEdition.isbn13.orEmpty(),
                            publicationYear = chosenEdition.publicationYear,
                            binding = chosenEdition.binding,
                            coverUrl = ref,
                        ),
                    )
                } catch (e: Exception) {
                    coverMessage = e.message ?: "Nie udało się zmienić okładki"
                } finally {
                    savingCover = false
                    pendingCoverEdition = null
                }
            }
        }
    }
    val editExistingCover = rememberLibraryCoverEditor(
        onEdited = saveChosenCover,
        onError = { coverMessage = it; pendingCoverEdition = null },
    )
    val chooseCoverPhoto = rememberLibraryCoverPicker(
        onPicked = editExistingCover,
        onError = { coverMessage = it; pendingCoverEdition = null },
    )
    val takeCoverPhoto = rememberLibraryCoverCamera(
        onPicked = editExistingCover,
        onError = { coverMessage = it; pendingCoverEdition = null },
    )

    if (addingEdition) {
        EditionEditorDialog(
            initial = null,
            onDismiss = { addingEdition = false },
            onSave = {
                onAddEdition(it)
                addingEdition = false
            },
        )
    }
    if (editingBook) {
        BookEditorDialog(
            initial = BookFormData(
                title = book.title,
                author = book.authors.joinToString("; "),
                description = book.description,
                seriesName = book.seriesName.orEmpty(),
                seriesOrder = book.seriesOrder,
                genres = book.genres,
                tags = book.tags,
                publisher = book.primaryEdition?.publisher.orEmpty(),
                isbn = book.primaryEdition?.isbn13.orEmpty(),
                publicationYear = book.primaryEdition?.publicationYear,
                binding = book.primaryEdition?.binding ?: BookBinding.UNKNOWN,
                coverUrl = book.primaryEdition?.coverUrl,
            ),
            onDismiss = { editingBook = false },
            onSave = {
                onUpdateBook(it)
                editingBook = false
            },
        )
    }
    if (deletingBook) {
        ConfirmDeleteDialog(
            title = "Usunąć książkę?",
            body = "Książka „" + book.title + "” wraz z wydaniami, egzemplarzami i historią wypożyczeń zostanie usunięta. Najpierw trzeba zakończyć aktywne wypożyczenia.",
            onDismiss = { deletingBook = false },
            onConfirm = {
                deletingBook = false
                onDeleteBook()
            },
        )
    }
    val editingEdition = book.editions.firstOrNull { it.id == editingEditionId }
    if (editingEdition != null) {
        EditionEditorDialog(
            initial = editingEdition,
            onDismiss = { editingEditionId = null },
            onSave = {
                onUpdateEdition(editingEdition.id, it)
                editingEditionId = null
            },
        )
    }
    val deletingEdition = book.editions.firstOrNull { it.id == deletingEditionId }
    if (deletingEdition != null) {
        ConfirmDeleteDialog(
            title = "Usunąć wydanie?",
            body = "To wydanie, jego egzemplarze i ich historia wypożyczeń zostaną usunięte. Aktywne wypożyczenia muszą być wcześniej zakończone.",
            onDismiss = { deletingEditionId = null },
            onConfirm = {
                deletingEditionId = null
                onDeleteEdition(deletingEdition.id)
            },
        )
    }
    val deletingCopy = book.copies.firstOrNull { it.id == deletingCopyId }
    if (deletingCopy != null) {
        ConfirmDeleteDialog(
            title = "Usunąć egzemplarz?",
            body = "Egzemplarz i jego historia wypożyczeń zostaną usunięte z katalogu. Nie można usuwać wypożyczonego egzemplarza.",
            onDismiss = { deletingCopyId = null },
            onConfirm = {
                deletingCopyId = null
                onDeleteCopy(deletingCopy.id)
            },
        )
    }
    var previewEditionId by remember(book.id) {
        mutableStateOf(book.primaryEdition?.id)
    }
    val preview = book.editions.firstOrNull { it.id == previewEditionId } ?: book.primaryEdition

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(if (desktop) 28.dp else 16.dp),
    ) {
        OutlinedButton(onClick = onBack) { Text("← Wróć do biblioteki") }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { editingBook = true }) { Text("Edytuj książkę") }
            OutlinedButton(onClick = { deletingBook = true }) {
                Text("Usuń książkę", color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            book.title,
            style = MaterialTheme.typography.headlineMedium,
            color = LibraryColors.Paper,
            fontWeight = FontWeight.SemiBold,
        )
        Text(book.authors.joinToString(), color = LibraryColors.Muted)
        Spacer(Modifier.height(18.dp))

        if (desktop) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                if (preview != null) {
                    BookCover(book.title, preview, Modifier.width(168.dp))
                }
                BookInformation(book, preview, Modifier.weight(1f))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (preview != null) {
                    BookCover(book.title, preview, Modifier.width(110.dp))
                }
                BookInformation(book, preview, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(26.dp))
        BookCollectionsEditor(book, collections, onChange = onChangeBookCollections)
        if (!book.seriesName.isNullOrBlank()) {
            Spacer(Modifier.height(18.dp))
            Text("Seria: " + book.seriesName, color = LibraryColors.Paper,
                style = MaterialTheme.typography.titleMedium)
            Text(
                "Numer tego tomu: " + (book.seriesOrder?.toString() ?: "nieokreślony"),
                color = LibraryColors.Muted, fontSize = 12.sp,
            )
            relatedBooks.forEach { related ->
                OutlinedButton(onClick = { onOpenRelatedBook(related.id) }) {
                    Text((related.seriesOrder?.let { "Tom $it — " } ?: "") + related.title)
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        ReadingTracker(book.tracking, onUpdateTracking)
        Spacer(Modifier.height(24.dp))
        LoanPanel(book = book, onLend = onLendCopy, onReturn = onReturnLoan)
        Spacer(Modifier.height(24.dp))
        Text(
            "Wydania i okładki (" + book.editions.size + ")",
            style = MaterialTheme.typography.titleLarge,
            color = LibraryColors.Paper,
        )
        Spacer(Modifier.height(12.dp))
        if (coverMessage != null) {
            Text(coverMessage.orEmpty(), color = LibraryColors.Muted, fontSize = 12.sp)
        }
        Button(onClick = { addingEdition = true }) { Text("+ Dodaj wydanie") }
        Spacer(Modifier.height(14.dp))

        book.editions.forEach { edition ->
            val primary = book.primaryEdition?.id == edition.id
            val chosen = preview?.id == edition.id
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (chosen) LibraryColors.Elevated else LibraryColors.Panel)
                    .clickable { previewEditionId = edition.id }
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BookCover(book.title, edition, Modifier.width(70.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        edition.publisher ?: "Nieznane wydawnictwo",
                        color = LibraryColors.Paper,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                    )
                    Text(
                        bindingLabel(edition.binding) + " • " +
                            (edition.publicationYear?.toString() ?: "rok nieznany"),
                        color = LibraryColors.Muted,
                        fontSize = 11.sp,
                    )
                    Text(
                        "ISBN: " + (edition.isbn13 ?: "brak") +
                            " • egzemplarze: " + book.copiesForEdition(edition.id),
                        color = LibraryColors.Muted,
                        fontSize = 11.sp,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onAddCopy(edition.id) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        ) { Text("+ Egzemplarz", fontSize = 11.sp) }
                        val removableCopy = book.copies.lastOrNull {
                            it.editionId == edition.id && !it.lentOut
                        }
                        if (removableCopy != null) {
                            OutlinedButton(
                                onClick = { deletingCopyId = removableCopy.id },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            ) { Text("− Egzemplarz", fontSize = 11.sp) }
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedButton(
                            onClick = { editingEditionId = edition.id },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        ) { Text("Edytuj wydanie", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = { deletingEditionId = edition.id },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        ) { Text("Usuń wydanie", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            enabled = !savingCover,
                            onClick = {
                                pendingCoverEdition = edition.id
                                chooseCoverPhoto()
                            },
                        ) {
                            Text(if (edition.coverUrl == null) "Dodaj okładkę" else "Zmień okładkę",
                                fontSize = 11.sp)
                        }
                        if (takeCoverPhoto != null) {
                            OutlinedButton(
                                enabled = !savingCover,
                                onClick = {
                                    pendingCoverEdition = edition.id
                                    takeCoverPhoto()
                                },
                            ) { Text("Aparat", fontSize = 11.sp) }
                        }
                    }
                    if (primary) {
                        Text("★ Główna okładka", color = LibraryColors.Brass, fontSize = 12.sp)
                    } else {
                        OutlinedButton(
                            onClick = {
                                previewEditionId = edition.id
                                onMakePrimary(edition.id)
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        ) {
                            Text("Ustaw jako główną", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BookInformation(book: LibraryBook, preview: BookEdition?, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(book.description, color = LibraryColors.Paper, fontSize = 13.sp)
        Text("Posiadane egzemplarze: " + book.ownedCopyCount, color = LibraryColors.Brass)
        Text("Liczba wydań: " + book.editions.size, color = LibraryColors.Muted, fontSize = 12.sp)
        if (book.seriesName != null) {
            Text(
                "Seria: " + book.seriesName +
                    (book.seriesOrder?.let { " (tom $it)" } ?: ""),
                color = LibraryColors.Muted, fontSize = 12.sp,
            )
        }
        if (preview != null) {
            Text("Wydawnictwo: " + (preview.publisher ?: "brak"), color = LibraryColors.Muted, fontSize = 12.sp)
            Text("ISBN: " + (preview.isbn13 ?: "brak"), color = LibraryColors.Muted, fontSize = 12.sp)
            Text(
                "Oglądane wydanie: " + (preview.publicationYear?.toString() ?: "bez roku"),
                color = LibraryColors.Muted,
                fontSize = 12.sp,
            )
        }
    }
}

private fun bindingLabel(binding: BookBinding): String = when (binding) {
    BookBinding.HARD -> "Twarda oprawa"
    BookBinding.SOFT -> "Miękka oprawa"
    BookBinding.EBOOK -> "E-book"
    BookBinding.UNKNOWN -> "Nieznana oprawa"
}

@Composable
internal fun BookCover(
    title: String,
    edition: BookEdition,
    modifier: Modifier = Modifier,
) {
    val image by produceState<ImageBitmap?>(null, edition.coverUrl) {
        value = withContext(Dispatchers.IO) {
            val bytes = edition.coverUrl?.let { readLibraryImage(it) }
            runCatching { bytes?.decodeToImageBitmap() }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(
        topStart = 3.dp, topEnd = 9.dp, bottomEnd = 9.dp, bottomStart = 3.dp,
    )
    val colors = when (edition.placeholderStyle) {
        CoverStyle.NAVY -> listOf(Color(0xFF425B6A), Color(0xFF142731))
        CoverStyle.PLUM -> listOf(Color(0xFF744D67), Color(0xFF2D253C))
        CoverStyle.MOSS -> listOf(Color(0xFF637E68), Color(0xFF21352D))
        CoverStyle.AMBER -> listOf(Color(0xFF937449), Color(0xFF392C25))
    }
    Box(
        modifier = modifier.aspectRatio(0.73f).clip(shape)
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        // This polished placeholder stays visible while the remote image loads.
        Column(
            Modifier.fillMaxWidth().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val appearance = LocalLibraryAppearance.current
            if (appearance.emblemRef != null && appearance.useEmblemOnMissingCovers) {
                UserAppearanceImage(
                    appearance.emblemRef, "Własna ikona książki", Modifier.size(40.dp),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text("✦", color = LibraryColors.Brass, fontSize = 24.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                title.uppercase(),
                color = LibraryColors.Paper,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text("◆", color = LibraryColors.Brass, fontSize = 12.sp)
        }
        AnimatedVisibility(
            visible = image != null,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(animationSpec = tween(260)),
            exit = fadeOut(animationSpec = tween(140)),
        ) {
            image?.let { cover ->
                Image(
                    bitmap = cover,
                    contentDescription = "Okładka książki " + title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().background(LibraryColors.Panel),
                )
            }
        }
    }
}

@Composable
internal fun BookEditorDialog(
    initial: BookFormData?,
    defaultWishlist: Boolean = false,
    startWithPhoto: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (BookFormData) -> Unit,
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var author by remember(initial) { mutableStateOf(initial?.author.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var seriesName by remember(initial) { mutableStateOf(initial?.seriesName.orEmpty()) }
    var seriesOrder by remember(initial) { mutableStateOf(initial?.seriesOrder?.toString().orEmpty()) }
    var genres by remember(initial) { mutableStateOf(formatBookLabels(initial?.genres.orEmpty())) }
    var tags by remember(initial) { mutableStateOf(formatBookLabels(initial?.tags.orEmpty())) }
    var publisher by remember(initial) { mutableStateOf(initial?.publisher.orEmpty()) }
    var isbn by remember(initial) { mutableStateOf(initial?.isbn.orEmpty()) }
    var year by remember(initial) { mutableStateOf(initial?.publicationYear?.toString().orEmpty()) }
    var binding by remember(initial) { mutableStateOf(initial?.binding ?: BookBinding.UNKNOWN) }
    var coverUrl by remember(initial) { mutableStateOf(initial?.coverUrl) }
    var wishlistOnly by remember(initial) { mutableStateOf(initial?.wishlistOnly ?: defaultWishlist) }
    var advancedExpanded by remember(initial) { mutableStateOf(initial != null) }
    val validIsbn = isValidIsbn(isbn)
    val validYear = year.isBlank() || (year.toIntOrNull()?.let { it in 1450..2100 } == true)
    val validSeries = seriesOrder.isBlank() ||
        (seriesName.isNotBlank() && seriesOrder.toIntOrNull()?.let { it in 0..10000 } == true)
    val valid = title.isNotBlank() && validIsbn && validYear && validSeries

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Dodaj książkę" else "Edytuj książkę") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Książka", style = MaterialTheme.typography.titleMedium)
                if (initial == null) {
                    FilterChip(
                        selected = wishlistOnly,
                        onClick = { wishlistOnly = !wishlistOnly },
                        label = { Text("Lista życzeń — bez dodawania egzemplarza") },
                    )
                }
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Tytuł *") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = author, onValueChange = { author = it },
                    label = { Text("Autor (kilku oddziel średnikami)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = isbn, onValueChange = { isbn = it },
                    label = { Text("ISBN-10 lub ISBN-13") },
                    singleLine = true, isError = !validIsbn,
                    supportingText = {
                        if (!validIsbn) Text("ISBN musi mieć 10 lub 13 znaków (spacje i łączniki są dozwolone).")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                BookDiscoveryAssist(
                    title = title,
                    author = author,
                    isbn = isbn,
                    startWithPhoto = startWithPhoto,
                    onTitle = { title = it },
                    onAuthor = { author = it },
                    onIsbn = { isbn = it },
                    onCover = { coverUrl = it },
                    onResult = { found ->
                        title = found.title
                        if (author.isBlank() && found.authors.isNotBlank()) author = found.authors
                        // Unverified title matches must not silently replace scanned ISBN.
                        if (isbn.isBlank() && found.isbn.isNotBlank()) isbn = found.isbn
                        if (description.isBlank() && found.description.isNotBlank()) {
                            description = found.description
                        }
                        if (found.seriesName != null && seriesName.isBlank()) {
                            seriesName = found.seriesName
                        }
                        if (found.seriesOrder != null && seriesOrder.isBlank()) {
                            seriesOrder = found.seriesOrder.toString()
                        }
                        if (publisher.isBlank() && found.publisher.isNotBlank()) publisher = found.publisher
                        if (year.isBlank() && found.publicationYear != null) {
                            year = found.publicationYear.toString()
                        }
                        if (coverUrl == null && found.coverUrl != null) coverUrl = found.coverUrl
                    },
                )
                OutlinedButton(onClick = { advancedExpanded = !advancedExpanded }) {
                    Text(if (advancedExpanded) "Ukryj dodatkowe pola" else "Więcej szczegółów (opcjonalnie)")
                }
                if (advancedExpanded) {
                OutlinedTextField(
                    value = seriesName, onValueChange = { seriesName = it },
                    label = { Text("Seria (opcjonalnie)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = seriesOrder, onValueChange = { seriesOrder = it },
                    label = { Text("Numer tomu w serii (opcjonalnie)") },
                    singleLine = true, isError = !validSeries,
                    supportingText = {
                        if (!validSeries) Text("Wpisz nazwę serii i numer tomu od 0 do 10000.")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = genres, onValueChange = { genres = it },
                    label = { Text("Gatunki (oddziel przecinkami)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tags, onValueChange = { tags = it },
                    label = { Text("Własne tagi (oddziel przecinkami)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Opis / notatki") }, minLines = 2,
                    maxLines = 4, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (initial == null) "Pierwsze wydanie" else "Wydanie główne",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Wydawnictwo i ISBN dotyczą tylko tego wydania.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                OutlinedTextField(
                    value = publisher, onValueChange = { publisher = it },
                    label = { Text("Wydawnictwo") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = year, onValueChange = { year = it },
                    label = { Text("Rok wydania") },
                    singleLine = true, isError = !validYear,
                    supportingText = { if (!validYear) Text("Wpisz rok 1450–2100 albo pozostaw puste.") },
                    modifier = Modifier.fillMaxWidth(),
                )
                BindingSelector(binding, onChange = { binding = it })
                }
                CoverPickerSection(
                    title = title,
                    coverUrl = coverUrl,
                    onCoverChanged = { coverUrl = it },
                    author = author,
                    isbn = isbn,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        BookFormData(
                            title = title.trim(),
                            author = author.trim(),
                            description = description.trim(),
                            seriesName = seriesName.trim(),
                            seriesOrder = seriesOrder.toIntOrNull(),
                            genres = parseBookLabels(genres),
                            tags = parseBookLabels(tags),
                            publisher = publisher.trim(),
                            isbn = isbn.trim(),
                            publicationYear = year.toIntOrNull(),
                            binding = binding,
                            coverUrl = coverUrl,
                            wishlistOnly = wishlistOnly,
                        )
                    )
                },
                enabled = valid,
            ) { Text(if (initial == null) "Dodaj" else "Zapisz zmiany") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}

@Composable
private fun EditionEditorDialog(
    initial: BookEdition?,
    onDismiss: () -> Unit,
    onSave: (EditionFormData) -> Unit,
) {
    var publisher by remember(initial) { mutableStateOf(initial?.publisher.orEmpty()) }
    var isbn by remember(initial) { mutableStateOf(initial?.isbn13.orEmpty()) }
    var year by remember(initial) { mutableStateOf(initial?.publicationYear?.toString().orEmpty()) }
    var binding by remember(initial) { mutableStateOf(initial?.binding ?: BookBinding.UNKNOWN) }
    var coverUrl by remember(initial) { mutableStateOf(initial?.coverUrl) }
    val validIsbn = isValidIsbn(isbn)
    val validYear = year.isBlank() || (year.toIntOrNull()?.let { it in 1450..2100 } == true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Dodaj wydanie" else "Edytuj wydanie") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 390.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (initial == null) {
                    Text("Nowe wydanie otrzyma jeden egzemplarz; liczbę egzemplarzy możesz zmienić w szczegółach.")
                }
                OutlinedTextField(
                    value = publisher, onValueChange = { publisher = it },
                    label = { Text("Wydawnictwo") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = isbn, onValueChange = { isbn = it },
                    label = { Text("ISBN-10 lub ISBN-13") }, singleLine = true,
                    isError = !validIsbn,
                    supportingText = { if (!validIsbn) Text("Niepoprawna długość lub znaki ISBN.") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = year, onValueChange = { year = it },
                    label = { Text("Rok wydania") }, singleLine = true,
                    isError = !validYear,
                    supportingText = { if (!validYear) Text("Podaj rok 1450–2100.") },
                    modifier = Modifier.fillMaxWidth(),
                )
                BindingSelector(binding, onChange = { binding = it })
                IsbnAssist(
                    isbn = isbn,
                    onScanned = { isbn = it },
                    onResult = { found ->
                        isbn = found.isbn
                        if (found.publisher.isNotBlank()) publisher = found.publisher
                        if (found.publicationYear != null) year = found.publicationYear.toString()
                        if (found.coverUrl != null) coverUrl = found.coverUrl
                    },
                )
                CoverPickerSection(
                    title = "",
                    coverUrl = coverUrl,
                    onCoverChanged = { coverUrl = it },
                    isbn = isbn,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        EditionFormData(
                            publisher = publisher.trim(),
                            isbn = isbn.trim(),
                            publicationYear = year.toIntOrNull(),
                            binding = binding,
                            coverUrl = coverUrl,
                        )
                    )
                },
                enabled = validIsbn && validYear,
            ) { Text("Zapisz") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}

@Composable
private fun BindingSelector(binding: BookBinding, onChange: (BookBinding) -> Unit) {
    Text("Oprawa", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BookBinding.entries.forEach { value ->
            FilterChip(
                selected = binding == value,
                onClick = { onChange(value) },
                label = { Text(bindingLabel(value)) },
            )
        }
    }
}

@Composable
private fun ConfirmDeleteDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Usuń", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}


/** User-triggered only: never silently changes existing metadata. */
@Composable
private fun IsbnAssist(
    isbn: String,
    onScanned: (String) -> Unit,
    onResult: (IsbnLookupResult) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var options by remember { mutableStateOf<IsbnLookupOptions?>(null) }

    fun find(code: String) {
        if (searching || !isValidIsbn(code) || code.isBlank()) return
        scope.launch {
            searching = true
            message = null
            try {
                val data = withContext(Dispatchers.IO) { lookupIsbnOptions(code) }
                if (data.editions.isEmpty()) {
                    message = "Nie znaleziono danych dla tego ISBN. Możesz wpisać je ręcznie."
                } else {
                    options = data
                }
            } catch (e: Exception) {
                message = "Nie udało się pobrać danych: " + (e.message ?: "brak internetu")
            } finally {
                searching = false
            }
        }
    }
    val scan = rememberLibraryIsbnScanner(
        onScanned = { code -> onScanned(code); find(code) },
        onError = { message = it },
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = { find(isbn) },
            enabled = !searching && isbn.isNotBlank() && isValidIsbn(isbn),
        ) { Text(if (searching) "Wyszukiwanie..." else "Znajdź wydania po ISBN") }
        if (scan != null) {
            OutlinedButton(onClick = scan, enabled = !searching) {
                Text("Skanuj kod aparatem")
            }
        }
    }
    if (message != null) {
        Text(message.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
    options?.let { available ->
        var selected by remember(available) { mutableStateOf(0) }
        var coverIndex by remember(selected) { mutableStateOf(0) }
        val edition = available.editions.getOrNull(selected)
        val covers = edition?.let { (it.coverChoices + listOfNotNull(it.coverUrl)).distinct() }.orEmpty()
        AlertDialog(
            onDismissRequest = { options = null },
            title = { Text("Wybierz wydanie książki") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text("Sprawdź język, źródło i ISBN przed uzupełnieniem danych.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    available.editions.forEachIndexed { i, item ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                selected = i
                                coverIndex = 0
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selected == i,
                                onClick = { selected = i; coverIndex = 0 },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontSize = 13.sp)
                                Text(
                                    (if (item.exactIsbn) "Zgodny ISBN" else "Inne wydanie — sprawdź") +
                                        " • " + (item.language ?: "język nieznany") +
                                        " • " + item.source,
                                    fontSize = 11.sp,
                                )
                                if (item.publisher.isNotBlank() || item.publicationYear != null) {
                                    Text(
                                        item.publisher + " " + (item.publicationYear?.toString() ?: ""),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                    if (edition != null) {
                        Text("ISBN: " + edition.isbn, fontSize = 12.sp)
                        if (edition.seriesName != null) {
                            Text("Seria: " + edition.seriesName +
                                (edition.seriesOrder?.let { " • tom $it" } ?: ""),
                                fontSize = 12.sp)
                        }
                    }
                    if (covers.isNotEmpty() && edition != null) {
                        Text("Okładka (" + (coverIndex + 1) + "/" + covers.size + ")",
                            fontSize = 12.sp)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            covers.forEachIndexed { i, url ->
                                Column {
                                    BookCover(edition.title,
                                        BookEdition(id = "isbn-preview-$i", coverUrl = url),
                                        Modifier.width(65.dp).clickable { coverIndex = i })
                                    RadioButton(
                                        selected = coverIndex == i,
                                        onClick = { coverIndex = i },
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = edition != null,
                    onClick = {
                        edition?.let {
                            onResult(it.copy(coverUrl = covers.getOrNull(coverIndex) ?: it.coverUrl))
                        }
                        options = null
                        message = "Uzupełniono wybrane dane. Sprawdź je przed zapisem."
                    },
                ) { Text("Użyj wydania") }
            },
            dismissButton = {
                TextButton(onClick = { options = null }) { Text("Anuluj") }
            },
        )
    }
}

private data class CoverSuggestion(
    val url: String,
    val source: String,
    val title: String,
    val exactEdition: Boolean,
)

/** Show distinct book/edition thumbnails before alternative sizes from the same book. */
private fun coverSuggestions(
    matches: List<IsbnLookupResult>,
    confirmed: Boolean,
): List<CoverSuggestion> {
    fun option(found: IsbnLookupResult, url: String) = CoverSuggestion(
        url = url,
        source = found.source,
        title = found.title,
        exactEdition = confirmed,
    )
    val main = matches.mapNotNull { found ->
        found.coverUrl?.let { option(found, it) } ?:
            found.coverChoices.firstOrNull()?.let { option(found, it) }
    }
    val alternatives = matches.flatMap { found ->
        found.coverChoices.map { option(found, it) }
    }
    return (main + alternatives).distinctBy { it.url }.take(16)
}

/**
 * Photos remain optional; the fallback cover is always usable.
 * Search first for the precise ISBN, then explicitly labeled title-only choices.
 */
@Composable
internal fun CoverPickerSection(
    title: String,
    coverUrl: String?,
    onCoverChanged: (String?) -> Unit,
    author: String = "",
    isbn: String = "",
    autoSuggest: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var suggested by remember(title, isbn) { mutableStateOf<List<CoverSuggestion>>(emptyList()) }
    var selectionOpen by remember { mutableStateOf(false) }
    var selectionIndex by remember { mutableIntStateOf(0) }

    var automaticSuggestions by remember { mutableStateOf<List<CoverSuggestion>>(emptyList()) }
    var automaticSearching by remember { mutableStateOf(false) }
    var automaticFailed by remember { mutableStateOf(false) }
    // Local, bounded cache: edits to the form won't repeatedly hit rate-limited APIs.
    val automaticCache = remember { mutableMapOf<String, List<CoverSuggestion>>() }

    LaunchedEffect(autoSuggest, title.trim(), author.trim(), coverUrl) {
        automaticSuggestions = emptyList()
        automaticSearching = false
        automaticFailed = false
        if (!autoSuggest || coverUrl != null || title.trim().length < 4) return@LaunchedEffect

        // One lookup after the reader finishes typing, never one request per keypress.
        delay(1_500)
        val lookupTitle = title.trim()
        val lookupAuthor = author.trim()
        val key = lookupTitle.lowercase() + "|" + lookupAuthor.lowercase()
        val cached = automaticCache[key]
        if (cached != null) {
            automaticSuggestions = cached
            return@LaunchedEffect
        }

        automaticSearching = true
        try {
            val results = withContext(Dispatchers.IO) {
                lookupBooksByTitle(lookupTitle, lookupAuthor)
            }
            val covers = coverSuggestions(results, confirmed = false)
            if (automaticCache.size >= 6) automaticCache.remove(automaticCache.keys.first())
            automaticCache[key] = covers
            automaticSuggestions = covers
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            automaticFailed = true
        } finally {
            automaticSearching = false
        }
    }

    val savePhoto: (ByteArray) -> Unit = { bytes ->
        scope.launch {
            saving = true
            message = null
            try {
                withContext(Dispatchers.Default) { bytes.decodeToImageBitmap() }
                val reference = withContext(Dispatchers.IO) { saveLibraryImage(bytes) }
                onCoverChanged(reference)
                message = "Okładka została zapisana na urządzeniu."
            } catch (e: Exception) {
                message = e.message ?: "Nie udało się zapisać zdjęcia."
            } finally {
                saving = false
            }
        }
    }

    val editPhoto = rememberLibraryCoverEditor(
        onEdited = savePhoto,
        onError = { message = it },
    )
    val gallery = rememberLibraryCoverPicker(
        onPicked = editPhoto,
        onError = { message = it },
    )
    val camera = rememberLibraryCoverCamera(
        onPicked = editPhoto,
        onError = { message = it },
    )

    fun findCovers() {
        if (searching) return
        // The automatic lookup has already retrieved these title-only covers.
        // Reuse them instead of issuing four more API requests.
        if (autoSuggest && automaticSuggestions.isNotEmpty() &&
            (isbn.isBlank() || !isValidIsbn(isbn))) {
            suggested = automaticSuggestions
            selectionIndex = 0
            selectionOpen = true
            return
        }
        if (title.trim().length < 3 && !(isbn.isNotBlank() && isValidIsbn(isbn))) {
            message = "Wpisz tytuł lub ISBN, aby wyszukać okładkę."
            return
        }
        scope.launch {
            searching = true
            message = null
            suggested = emptyList()
            try {
                val matches = withContext(Dispatchers.IO) {
                    val confirmed = if (isbn.isNotBlank() && isValidIsbn(isbn)) {
                        runCatching { lookupIsbnOptions(isbn).editions.filter { it.exactIsbn } }
                            .getOrDefault(emptyList())
                    } else emptyList()
                    val havePhotos = confirmed.any { it.coverUrl != null || it.coverChoices.isNotEmpty() }
                    val related = if (!havePhotos && title.trim().length >= 3) {
                        runCatching { lookupBooksByTitle(title, author) }
                            .getOrDefault(emptyList())
                    } else emptyList()
                    (coverSuggestions(confirmed, confirmed = true) +
                        coverSuggestions(related, confirmed = false))
                        .distinctBy { it.url }.take(16)
                }
                suggested = matches
                if (matches.isNotEmpty()) {
                    selectionIndex = 0
                    selectionOpen = true
                } else {
                    message = "Nie znaleziono zdjęcia w katalogach. Wybierz galerię lub aparat."
                }
            } catch (e: Exception) {
                message = "Wyszukiwanie zdjęć nie powiodło się. Możesz dodać własne."
            } finally {
                searching = false
            }
        }
    }

    Text("Okładka", style = MaterialTheme.typography.titleSmall)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(title.ifBlank { "Moja książka" },
            BookEdition(id = "cover-preview", coverUrl = coverUrl), Modifier.width(88.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                if (coverUrl == null) "Brak zdjęcia? Dodaj własne lub poszukaj w katalogach."
                else "Możesz zmienić wybraną okładkę.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = gallery, enabled = !saving && !searching) {
                Text("Z galerii")
            }
            if (camera != null) {
                OutlinedButton(onClick = camera, enabled = !saving && !searching) {
                    Text("Zrób zdjęcie")
                }
            }
        }
    }
    if (autoSuggest && coverUrl == null && title.trim().length >= 4) {
        if (automaticSearching) {
            Text(
                "Szukam pasujących okładek…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        } else if (automaticSuggestions.isNotEmpty()) {
            Text(
                "Proponowane po tytule",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                "Okładka może pochodzić z innego wydania. Dotknij wybranej, aby ją ustawić.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                automaticSuggestions.take(3).forEachIndexed { index, option ->
                    OutlinedCard(
                        modifier = Modifier.width(92.dp).clickable {
                            onCoverChanged(option.url)
                        },
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            BookCover(
                                option.title,
                                BookEdition(
                                    id = "auto-cover-$index",
                                    coverUrl = option.url,
                                ),
                                Modifier.fillMaxWidth(),
                            )
                            Text(
                                "Wybierz",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
            if (automaticSuggestions.size > 3) {
                TextButton(onClick = {
                    suggested = automaticSuggestions
                    selectionIndex = 0
                    selectionOpen = true
                }) { Text("Pozostałe propozycje") }
            }
        } else if (automaticFailed) {
            Text(
                "Nie udało się pobrać propozycji. Możesz spróbować ręcznie.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    OutlinedButton(
        onClick = ::findCovers,
        enabled = !saving && !searching && !automaticSearching &&
            (title.trim().length >= 3 || isbn.isNotBlank() && isValidIsbn(isbn)),
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (searching) "Szukam okładek…" else "Znajdź więcej okładek") }
    if (coverUrl != null) {
        TextButton(onClick = { onCoverChanged(null) }, enabled = !saving) {
            Text("Usuń okładkę")
        }
    }
    if (saving || searching) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    message?.let {
        Text(it, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (selectionOpen && suggested.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { selectionOpen = false },
            title = { Text("Wybierz okładkę") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text(
                        "Zdjęcia z wyszukiwania po tytule mogą przedstawiać inne wydanie. " +
                            "Porównaj okładkę ze swoją książką.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    suggested.forEachIndexed { index, candidate ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { selectionIndex = index }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BookCover(
                                candidate.title,
                                BookEdition(id = "cover-option-$index", coverUrl = candidate.url),
                                Modifier.width(67.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(candidate.title, maxLines = 2,
                                    style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (candidate.exactEdition) "Zgodny ISBN · " + candidate.source
                                    else "Inne możliwe wydanie · " + candidate.source,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            RadioButton(
                                selected = selectionIndex == index,
                                onClick = { selectionIndex = index },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    suggested.getOrNull(selectionIndex)?.let { onCoverChanged(it.url) }
                    selectionOpen = false
                }) { Text("Użyj okładki") }
            },
            dismissButton = {
                TextButton(onClick = { selectionOpen = false }) { Text("Anuluj") }
            },
        )
    }
}
@Composable
private fun ReadingTracker(
    tracking: BookTracking,
    onChange: (BookTracking) -> Unit,
) {
    var editingProgress by remember { mutableStateOf(false) }
    if (editingProgress) {
        ReadingProgressDialog(
            current = tracking,
            onDismiss = { editingProgress = false },
            onSave = {
                onChange(it)
                editingProgress = false
            },
        )
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(LibraryColors.Panel).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Czytanie i lista życzeń", style = MaterialTheme.typography.titleLarge,
            color = LibraryColors.Paper)
        FilterChip(
            selected = tracking.isWishlisted,
            onClick = { onChange(tracking.copy(isWishlisted = !tracking.isWishlisted)) },
            label = { Text(if (tracking.isWishlisted) "☆ Na liście życzeń" else "+ Dodaj do życzeń") },
        )
        Text("Status czytania", color = LibraryColors.Muted, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ReadingStatus.UNREAD to "Nieczytana",
                ReadingStatus.READING to "Czytam",
                ReadingStatus.FINISHED to "Przeczytana",
                ReadingStatus.ABANDONED to "Odłożona",
            ).forEach { (state, label) ->
                FilterChip(
                    selected = tracking.readingStatus == state,
                    onClick = { onChange(tracking.copy(readingStatus = state)) },
                    label = { Text(label) },
                )
            }
        }
        val progress = tracking.progressPercent
        Text(
            if (progress == null) "Postęp: brak liczby stron"
            else "Postęp: " + tracking.currentPage + " / " + tracking.totalPages + " stron (" + progress + "%)",
            color = LibraryColors.Paper,
            fontSize = 13.sp,
        )
        if (progress != null) {
            androidx.compose.material3.LinearProgressIndicator(
                progress = { (progress / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text("Ocena: " + if (tracking.rating == 0) "brak" else "★".repeat(tracking.rating),
            color = LibraryColors.Brass, fontSize = 13.sp)
        OutlinedButton(onClick = { editingProgress = true }) {
            Text("Edytuj strony i ocenę")
        }
    }
}

@Composable
private fun ReadingProgressDialog(
    current: BookTracking,
    onDismiss: () -> Unit,
    onSave: (BookTracking) -> Unit,
) {
    var page by remember { mutableStateOf(current.currentPage.toString()) }
    var total by remember { mutableStateOf(
        if (current.totalPages == 0) "" else current.totalPages.toString()
    ) }
    var rating by remember { mutableStateOf(current.rating) }
    val pageInt = page.toIntOrNull()
    val totalInt = if (total.isBlank()) 0 else total.toIntOrNull()
    val valid = pageInt != null && pageInt >= 0 && totalInt != null &&
        totalInt >= 0 && (totalInt == 0 && pageInt == 0 || totalInt > 0 && pageInt <= totalInt)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Postęp czytania") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = page,
                    onValueChange = { page = it },
                    label = { Text("Aktualna strona") },
                    singleLine = true, isError = !valid,
                )
                OutlinedTextField(
                    value = total,
                    onValueChange = { total = it },
                    label = { Text("Łączna liczba stron") },
                    singleLine = true, isError = !valid,
                )
                Text("Ocena (opcjonalnie)", color = LibraryColors.Paper)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..5).forEach { star ->
                        FilterChip(
                            selected = rating == star,
                            onClick = { rating = star },
                            label = { Text(if (star == 0) "Brak" else star.toString() + " ★") },
                        )
                    }
                }
                if (!valid) {
                    Text("Strona musi być nieujemna i nie może przekraczać całkowitej liczby stron.",
                        color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pageInt != null && totalInt != null) {
                    onSave(current.copy(currentPage = pageInt, totalPages = totalInt, rating = rating))
                }
            }, enabled = valid) { Text("Zapisz") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}
