package org.example.project.feature.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.example.project.core.database.LibraryRepository
import org.example.project.core.model.BookCollection
import org.example.project.core.model.BookFormData
import org.example.project.core.model.EditionFormData
import org.example.project.core.model.CopyOwnership
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.ReadingStatus
import org.example.project.core.model.formatLoanDate
import org.example.project.core.settings.LibraryAppearance

// Separate phone navigation; the desktop UI remains unchanged.
private enum class PhonePage { HOME, CATALOG, STATS, SETTINGS, PROFILE, BOOKCASE, REVIEW }
private enum class PhoneCategory(val title: String) {
    ALL("Wszystkie książki"),
    WISHLIST("Lista życzeń"),
    FINISHED("Przeczytane"),
    READING("Aktualnie czytam"),
    UNREAD("Nieprzeczytane"),
    LOANS("Wypożyczenia"),
    SHELVES("Moje półki"),
    SERIES("Serie książkowe"),
}
private enum class PhoneSort(val label: String) {
    TITLE("Tytuł"), AUTHOR("Autor"), COPIES("Egzemplarze")
}
private enum class LoanDirection { ALL, BORROWED, LENT }

private fun PhoneCategory.icon(): ImageVector = when (this) {
    PhoneCategory.ALL -> Icons.Outlined.MenuBook
    PhoneCategory.WISHLIST -> Icons.Outlined.FavoriteBorder
    PhoneCategory.FINISHED -> Icons.Outlined.CheckCircleOutline
    PhoneCategory.READING -> Icons.Outlined.AutoStories
    PhoneCategory.UNREAD -> Icons.Outlined.BookmarkBorder
    PhoneCategory.LOANS -> Icons.Outlined.SwapHoriz
    PhoneCategory.SHELVES -> Icons.Outlined.FolderOpen
    PhoneCategory.SERIES -> Icons.Outlined.CollectionsBookmark
}

private fun matchesCategory(book: LibraryBook, category: PhoneCategory): Boolean = when (category) {
    PhoneCategory.ALL -> true
    PhoneCategory.WISHLIST -> book.tracking.isWishlisted
    PhoneCategory.FINISHED -> book.tracking.readingStatus == ReadingStatus.FINISHED
    PhoneCategory.READING -> book.tracking.readingStatus == ReadingStatus.READING
    PhoneCategory.UNREAD -> book.ownedCopyCount > 0 && book.tracking.readingStatus == ReadingStatus.UNREAD
    PhoneCategory.LOANS -> book.activeLoans.isNotEmpty() ||
        book.copies.any { it.ownership == CopyOwnership.BORROWED }
    PhoneCategory.SHELVES -> book.collectionIds.isNotEmpty()
    PhoneCategory.SERIES -> !book.seriesName.isNullOrBlank()
}

private fun matchesBookQuery(book: LibraryBook, query: String): Boolean =
    fuzzyBookMatch(book, query)

private fun categoryCount(
    category: PhoneCategory,
    books: List<LibraryBook>,
    collections: List<BookCollection>,
): Int = when (category) {
    PhoneCategory.SHELVES -> collections.size
    PhoneCategory.SERIES -> books.mapNotNull { it.seriesName?.trim()?.lowercase() }
        .filter { it.isNotBlank() }.distinct().size
    else -> books.count { matchesCategory(it, category) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileLibraryOverview(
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
    onAddCollection: (String, String) -> Unit,
    onUpdateCollection: (String, String, String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onOpenSync: () -> Unit,
    onOpenBook: (String) -> Unit,
    onAddBook: (BookFormData) -> Unit,
    onAddBookConfirmed: suspend (BookFormData) -> Boolean,
    onUpdateBook: (String, BookFormData) -> Unit,
    onAcceptMetadataSuggestion: suspend (String, org.example.project.core.catalog.IsbnLookupResult) -> Boolean,
    onAddCopy: (String, String) -> Unit,
    onAddCopyConfirmed: suspend (String, String) -> Boolean,
    onAddEdition: (String, EditionFormData) -> Unit,
    onAddEditionConfirmed: suspend (String, EditionFormData) -> Boolean,
    onLendCopy: (String, String, String, Int?, String) -> Unit,
    onReturnLoan: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pageName by rememberSaveable { mutableStateOf(PhonePage.HOME.name) }
    var categoryName by rememberSaveable { mutableStateOf(PhoneCategory.ALL.name) }
    val page = PhonePage.valueOf(pageName)
    val category = PhoneCategory.valueOf(categoryName)
    var homeQuery by rememberSaveable { mutableStateOf("") }
    var catalogQuery by rememberSaveable { mutableStateOf("") }
    var selectedShelfId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSeries by rememberSaveable { mutableStateOf<String?>(null) }
    var statusFilter by rememberSaveable { mutableStateOf("Wszystkie") }
    var loanDirectionName by rememberSaveable { mutableStateOf(LoanDirection.ALL.name) }
    var selectedGenre by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    var sortName by rememberSaveable { mutableStateOf(PhoneSort.TITLE.name) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var quickBookId by remember { mutableStateOf<String?>(null) }
    var lendingSelection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var returningSelection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var recentQueries by rememberSaveable { mutableStateOf(listOf<String>()) }
    var trackingRevision by remember { mutableIntStateOf(0) }
    var addMenu by remember { mutableStateOf(false) }
    var addingBook by remember { mutableStateOf(false) }
    var addSuccessMessage by remember { mutableStateOf("Dodano książkę") }
    var addMode by remember { mutableStateOf(MobileAddMode.MANUAL) }
    var batchOpen by remember { mutableStateOf(false) }
    var filterDialog by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var showShelfManager by remember { mutableStateOf(false) }
    val homeGridState = rememberLazyGridState()
    val catalogGridState = rememberLazyGridState()

    fun recordQuery(value: String) {
        if (value.trim().length >= 2) {
            recentQueries = (listOf(value.trim()) +
                recentQueries.filterNot { it.equals(value.trim(), ignoreCase = true) }).take(5)
        }
    }

    fun quickSetStatus(book: LibraryBook, status: ReadingStatus) {
        val original = book.tracking
        val desired = original.copy(readingStatus = status)
        if (original == desired) return
        trackingRevision++
        val revision = trackingRevision
        scope.launch {
            try {
                repository.setTracking(book.id, desired)
                onLocalEdit()
                val response = snackbarHostState.showSnackbar(
                    message = "Zmieniono status",
                    actionLabel = "Cofnij",
                    withDismissAction = true,
                    duration = SnackbarDuration.Short,
                )
                if (response == SnackbarResult.ActionPerformed &&
                    revision == trackingRevision &&
                    repository.books.value.firstOrNull { it.id == book.id }?.tracking == desired) {
                    repository.setTracking(book.id, original)
                    onLocalEdit()
                }
            } catch (e: Exception) {
                snackbarHostState.showSnackbar(e.message ?: "Nie zapisano statusu")
            }
        }
    }

    fun quickToggleWishlist(book: LibraryBook) {
        val original = book.tracking
        val desired = original.copy(isWishlisted = !original.isWishlisted)
        trackingRevision++
        val revision = trackingRevision
        scope.launch {
            try {
                repository.setTracking(book.id, desired)
                onLocalEdit()
                val response = snackbarHostState.showSnackbar(
                    message = if (desired.isWishlisted) "Dodano do życzeń" else "Usunięto z życzeń",
                    actionLabel = "Cofnij",
                    withDismissAction = true,
                    duration = SnackbarDuration.Short,
                )
                if (response == SnackbarResult.ActionPerformed &&
                    revision == trackingRevision &&
                    repository.books.value.firstOrNull { it.id == book.id }?.tracking == desired) {
                    repository.setTracking(book.id, original)
                    onLocalEdit()
                }
            } catch (e: Exception) {
                snackbarHostState.showSnackbar(e.message ?: "Nie zapisano zmiany")
            }
        }
    }

    fun openCategory(chosen: PhoneCategory) {
        categoryName = chosen.name
        pageName = PhonePage.CATALOG.name
        catalogQuery = ""
        statusFilter = "Wszystkie"
        selectedGenre = null
        selectedTag = null
        selectedShelfId = null
        selectedSeries = null
        loanDirectionName = LoanDirection.ALL.name
    }

    fun navigateBack() {
        if (page == PhonePage.CATALOG && category == PhoneCategory.SHELVES && selectedShelfId != null) {
            selectedShelfId = null
        } else if (page == PhonePage.CATALOG && category == PhoneCategory.SERIES && selectedSeries != null) {
            selectedSeries = null
        } else {
            pageName = PhonePage.HOME.name
        }
    }

    LibraryBackHandler(enabled = !addingBook && (addMenu || page != PhonePage.HOME)) {
        if (addMenu) addMenu = false else navigateBack()
    }

    val ownedCopies = books.sumOf { it.ownedCopyCount }
    val selectedShelf = collections.firstOrNull { it.id == selectedShelfId }
    val pageTitle = when (page) {
        PhonePage.HOME -> appearance.libraryName.ifBlank { "Moja biblioteka" }
        PhonePage.CATALOG -> selectedShelf?.name ?: selectedSeries ?: category.title
        PhonePage.STATS -> "Statystyki"
        PhonePage.SETTINGS -> "Ustawienia"
        PhonePage.PROFILE -> "Profil"
        PhonePage.BOOKCASE -> "Wirtualny regał"
        PhonePage.REVIEW -> "Porządkowanie"
    }
    val categories = PhoneCategory.entries
    val genreOptions = books.flatMap { it.genres }.distinctBy { it.lowercase() }.sorted()
    val tagOptions = books.flatMap { it.tags }.distinctBy { it.lowercase() }.sorted()
    val filteredBooks = books.asSequence()
        .filter { matchesCategory(it, category) }
        .filter { category != PhoneCategory.SHELVES || selectedShelfId == null || selectedShelfId in it.collectionIds }
        .filter {
            category != PhoneCategory.SERIES || selectedSeries == null ||
                it.seriesName.equals(selectedSeries, ignoreCase = true)
        }
        .filter {
            if (category != PhoneCategory.LOANS) true else when (LoanDirection.valueOf(loanDirectionName)) {
                LoanDirection.ALL -> true
                LoanDirection.BORROWED -> it.copies.any { copy -> copy.ownership == CopyOwnership.BORROWED }
                LoanDirection.LENT -> it.activeLoans.isNotEmpty()
            }
        }
        .filter {
            category != PhoneCategory.ALL || when (statusFilter) {
                "Nieprzeczytane" -> matchesCategory(it, PhoneCategory.UNREAD)
                "Przeczytane" -> matchesCategory(it, PhoneCategory.FINISHED)
                "Czytam" -> matchesCategory(it, PhoneCategory.READING)
                else -> true
            }
        }
        .filter { matchesBookQuery(it, catalogQuery) }
        .filter { selectedGenre == null || it.genres.any { genre -> genre.equals(selectedGenre, true) } }
        .filter { selectedTag == null || it.tags.any { tag -> tag.equals(selectedTag, true) } }
        .toList()
        .let { found ->
            when (PhoneSort.valueOf(sortName)) {
                PhoneSort.TITLE -> if (category == PhoneCategory.SERIES) found.sortedWith(
                    compareBy<LibraryBook> { it.seriesName.orEmpty().lowercase() }
                        .thenBy { it.seriesOrder ?: Int.MAX_VALUE }
                        .thenBy { it.title.lowercase() }
                ) else found.sortedBy { it.title.lowercase() }
                PhoneSort.AUTHOR -> found.sortedBy { it.authors.firstOrNull()?.lowercase().orEmpty() }
                PhoneSort.COPIES -> found.sortedWith(
                    compareByDescending<LibraryBook> { it.ownedCopyCount }.thenBy { it.title.lowercase() }
                )
            }
        }

    if (addingBook) {
        MobileBookAddScreen(
            mode = addMode,
            defaultWishlist = page == PhonePage.CATALOG && category == PhoneCategory.WISHLIST,
            existingBooks = books,
            onBack = { addingBook = false },
            onSave = { book ->
                addSuccessMessage = "Dodano książkę"
                onAddBookConfirmed(book)
            },
            onSaved = {
                addingBook = false
                scope.launch { snackbarHostState.showSnackbar(addSuccessMessage) }
            },
            onOpenExisting = { bookId ->
                addingBook = false
                onOpenBook(bookId)
            },
            onAddCopy = { bookId, editionId ->
                addSuccessMessage = "Dodano egzemplarz"
                onAddCopyConfirmed(bookId, editionId)
            },
            onAddEdition = { bookId, edition ->
                addSuccessMessage = "Dodano wydanie"
                onAddEditionConfirmed(bookId, edition)
            },
            onBulkScan = {
                addingBook = false
                batchOpen = true
            },
            modifier = modifier.fillMaxSize(),
        )
        return
    }
    val quickBook = books.firstOrNull { it.id == quickBookId }
    if (quickBook != null) {
        MobileBookQuickActions(
            book = quickBook,
            onDismiss = { quickBookId = null },
            onOpenBook = { onOpenBook(quickBook.id) },
            onSetStatus = { status -> quickSetStatus(quickBook, status) },
            onToggleWishlist = { quickToggleWishlist(quickBook) },
            onAddCopy = { editionId ->
                onAddCopy(quickBook.id, editionId)
                scope.launch { snackbarHostState.showSnackbar("Dodano egzemplarz") }
            },
            onLend = { copyId -> lendingSelection = quickBook.id to copyId },
            onReturn = { loanId -> returningSelection = quickBook.id to loanId },
        )
    }

    lendingSelection?.let { (bookId, copyId) ->
        val book = books.firstOrNull { it.id == bookId }
        val available = book?.copies?.any { copy ->
            copy.id == copyId && copy.ownership == CopyOwnership.OWNED &&
                !copy.lentOut && book.activeLoans.none { it.copyId == copy.id }
        } == true
        if (available) {
            LendDialog(
                onDismiss = { lendingSelection = null },
                onSave = { borrower, days, note ->
                    onLendCopy(bookId, copyId, borrower, days, note)
                    lendingSelection = null
                    scope.launch { snackbarHostState.showSnackbar("Zapisano wypożyczenie") }
                },
            )
        } else {
            LaunchedEffect(bookId, copyId) { lendingSelection = null }
        }
    }

    returningSelection?.let { (bookId, loanId) ->
        val active = books.firstOrNull { it.id == bookId }
            ?.activeLoans?.firstOrNull { it.id == loanId }
        if (active != null) {
            AlertDialog(
                onDismissRequest = { returningSelection = null },
                title = { Text("Potwierdź zwrot") },
                text = {
                    Text("Oznaczyć zwrot od: " + active.borrower +
                        "? Historia wypożyczenia zostanie zachowana.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        onReturnLoan(bookId, loanId)
                        returningSelection = null
                        scope.launch { snackbarHostState.showSnackbar("Zapisano zwrot") }
                    }) { Text("Zwrócono") }
                },
                dismissButton = {
                    TextButton(onClick = { returningSelection = null }) { Text("Anuluj") }
                },
            )
        } else {
            LaunchedEffect(bookId, loanId) { returningSelection = null }
        }
    }

    if (batchOpen) {
        BatchScanDialog(
            alreadyOwned = books.flatMap { it.editions }
                .mapNotNull { it.isbn13?.let(::canonicalBatchIsbn) }.toSet(),
            onDismiss = { batchOpen = false },
            onImport = { forms -> forms.forEach(onAddBook) },
        )
    }
    if (filterDialog) {
        AlertDialog(
            onDismissRequest = { filterDialog = false },
            title = { Text("Filtruj książki") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Gatunek", style = MaterialTheme.typography.titleSmall)
                    MobileFilterChoices(genreOptions, selectedGenre, { selectedGenre = it })
                    Text("Tag", style = MaterialTheme.typography.titleSmall)
                    MobileFilterChoices(tagOptions, selectedTag, { selectedTag = it })
                }
            },
            confirmButton = { TextButton(onClick = { filterDialog = false }) { Text("Gotowe") } },
            dismissButton = {
                TextButton(onClick = { selectedGenre = null; selectedTag = null; filterDialog = false }) {
                    Text("Wyczyść")
                }
            },
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pageTitle, modifier = Modifier.weight(1f, fill = false),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (page == PhonePage.HOME) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    "$ownedCopies egz.", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    if (page != PhonePage.HOME) {
                        IconButton(onClick = { navigateBack() }) {
                            Icon(Icons.Outlined.ArrowBack, contentDescription = "Wróć")
                        }
                    }
                },
                actions = {
                    if (page == PhonePage.HOME) {
                        IconButton(onClick = { pageName = PhonePage.PROFILE.name }) {
                            Icon(Icons.Outlined.AccountCircle, contentDescription = "Profil — w przygotowaniu")
                        }
                        IconButton(onClick = { pageName = PhonePage.SETTINGS.name }) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Ustawienia")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
                NavigationBarItem(
                    selected = page == PhonePage.HOME,
                    onClick = { pageName = PhonePage.HOME.name },
                    icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                    label = { Text("Start") },
                )
                NavigationBarItem(
                    selected = page == PhonePage.CATALOG,
                    onClick = { openCategory(PhoneCategory.ALL) },
                    icon = { Icon(Icons.Outlined.MenuBook, contentDescription = null) },
                    label = { Text("Książki") },
                )
                NavigationBarItem(
                    selected = page == PhonePage.STATS,
                    onClick = { pageName = PhonePage.STATS.name },
                    icon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                    label = { Text("Statystyki") },
                )
            }
        },
    ) { padding ->
        Crossfade(
            targetState = page,
            animationSpec = tween(190),
            label = "Zmiana widoku biblioteki",
            modifier = Modifier.fillMaxSize(),
        ) { shownPage ->
        when (shownPage) {
            PhonePage.HOME -> {
                val results = books.filter { matchesBookQuery(it, homeQuery) }
                    .sortedBy { it.title.lowercase() }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize().padding(padding),
                    state = homeGridState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        MobileSearchField(
                            query = homeQuery,
                            onQueryChange = { homeQuery = it },
                            placeholder = "Szukaj książek, autorów, ISBN...",
                            books = books,
                            recentQueries = recentQueries,
                            onRecent = { homeQuery = it },
                            onOpenBook = { id ->
                                recordQuery(homeQuery)
                                onOpenBook(id)
                            },
                        )
                    }
                    if (homeQuery.isBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "Twoje zbiory", modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        items(categories, key = { it.name }) { tile ->
                            MobileCategoryTile(tile, categoryCount(tile, books, collections)) {
                                openCategory(tile)
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "Narzędzia", modifier = Modifier.padding(top = 18.dp),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                MobileToolRow("Wirtualny regał", Icons.Outlined.FolderOpen) {
                                    pageName = PhonePage.BOOKCASE.name
                                }
                                MobileToolRow("Porządkowanie biblioteki", Icons.Outlined.Tune) {
                                    pageName = PhonePage.REVIEW.name
                                }
                                MobileSyncStatusCard(
                                    status = autoSyncStatus,
                                    pendingLocalChanges = pendingLocalChanges,
                                    lastSuccessfulSyncAt = lastSuccessfulSyncAt,
                                    autoEnabled = appearance.autoLanSync,
                                    onSyncNow = onSyncNow,
                                    onOpenSync = onOpenSync,
                                )
                            }
                        }
                    } else {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "Wyniki wyszukiwania (" + results.size + ")",
                                modifier = Modifier.padding(top = 12.dp),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        if (results.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                MobileEmptyState("Nie znaleziono książek", "Spróbuj wpisać inny tytuł, autora lub ISBN.")
                            }
                        } else {
                            items(results, key = { it.id }) { book ->
                                MobileBookTile(
                                    book = book,
                                    onClick = {
                                        recordQuery(if (page == PhonePage.HOME) homeQuery else catalogQuery)
                                        onOpenBook(book.id)
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        quickBookId = book.id
                                    },
                                )
                            }
                        }
                    }
                }
            }
            PhonePage.CATALOG -> {
                if (category == PhoneCategory.SHELVES && selectedShelfId == null) {
                    LazyColumn(
                        Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text(
                                collections.size.toString() + " półek • książka może należeć do kilku półek",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        item {
                            OutlinedButton(onClick = { showShelfManager = !showShelfManager }) {
                                Text(if (showShelfManager) "Ukryj zarządzanie półkami" else "Zarządzaj półkami")
                            }
                        }
                        if (showShelfManager) {
                            item {
                                CollectionsManager(collections, books, onAddCollection, onUpdateCollection, onDeleteCollection)
                            }
                        }
                        if (collections.isEmpty()) {
                            item { MobileEmptyState("Brak półek", "Utwórz półkę, aby uporządkować swoje książki.") }
                        }
                        items(collections.size, key = { collections[it].id }) { index ->
                            val shelf = collections[index]
                            Card(onClick = { selectedShelfId = shelf.id }, shape = RoundedCornerShape(20.dp)) {
                                ListItem(
                                    headlineContent = { Text(shelf.name) },
                                    supportingContent = {
                                        Text(books.count { shelf.id in it.collectionIds }.toString() + " książek")
                                    },
                                    leadingContent = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
                                    trailingContent = { Icon(Icons.Outlined.ChevronRight, contentDescription = null) },
                                )
                            }
                        }
                    }
                } else if (category == PhoneCategory.SERIES && selectedSeries == null) {
                    val series = books.mapNotNull { it.seriesName?.trim() }
                        .filter { it.isNotBlank() }.distinctBy { it.lowercase() }.sorted()
                    LazyColumn(
                        Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text(
                                series.size.toString() + " serii w bibliotece",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (series.isEmpty()) {
                            item { MobileEmptyState("Brak serii", "Dodaj nazwę serii w szczegółach książki.") }
                        }
                        items(series.size, key = { series[it] }) { index ->
                            val name = series[index]
                            Card(onClick = { selectedSeries = name }, shape = RoundedCornerShape(20.dp)) {
                                ListItem(
                                    headlineContent = { Text(name) },
                                    supportingContent = {
                                        Text(books.count { it.seriesName.equals(name, true) }.toString() + " książek")
                                    },
                                    leadingContent = {
                                        Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null)
                                    },
                                    trailingContent = {
                                        Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                                    },
                                )
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize().padding(padding),
                        state = catalogGridState,
                        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 92.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            MobileSearchField(
                                query = catalogQuery,
                                onQueryChange = { catalogQuery = it },
                                placeholder = "Szukaj w tej kategorii...",
                                books = filteredBooks,
                                recentQueries = recentQueries,
                                onRecent = { catalogQuery = it },
                                onOpenBook = { id ->
                                    recordQuery(catalogQuery)
                                    onOpenBook(id)
                                },
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (category == PhoneCategory.ALL) {
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        listOf("Wszystkie", "Nieprzeczytane", "Przeczytane", "Czytam").forEach { value ->
                                            FilterChip(
                                                selected = statusFilter == value,
                                                onClick = { statusFilter = value },
                                                label = { Text(value) },
                                            )
                                        }
                                    }
                                }
                                if (category == PhoneCategory.LOANS) {
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        listOf(
                                            LoanDirection.ALL to "Wszystkie",
                                            LoanDirection.BORROWED to "Pożyczone od innych",
                                            LoanDirection.LENT to "Wypożyczone komuś",
                                        ).forEach { (value, label) ->
                                            FilterChip(
                                                selected = loanDirectionName == value.name,
                                                onClick = { loanDirectionName = value.name },
                                                label = { Text(label) },
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        filteredBooks.size.toString() + " książek",
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    IconButton(onClick = { filterDialog = true }) {
                                        BadgedBox(
                                            badge = {
                                                if (selectedGenre != null || selectedTag != null) Badge()
                                            },
                                        ) {
                                            Icon(Icons.Outlined.Tune, contentDescription = "Filtruj gatunek i tag")
                                        }
                                    }
                                    Box {
                                        TextButton(onClick = { sortMenu = true }) {
                                            Icon(Icons.Outlined.Sort, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text(PhoneSort.valueOf(sortName).label)
                                        }
                                        DropdownMenu(
                                            expanded = sortMenu,
                                            onDismissRequest = { sortMenu = false },
                                        ) {
                                            PhoneSort.entries.forEach { option ->
                                                DropdownMenuItem(
                                                    text = { Text(option.label) },
                                                    onClick = { sortName = option.name; sortMenu = false },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (category == PhoneCategory.SERIES && selectedSeries != null) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                SeriesProgressPanel(
                                    books = books,
                                    chosenSeries = selectedSeries,
                                    seriesTotals = appearance.seriesTotals,
                                    onSetTotal = { name, count ->
                                        val key = seriesKey(name)
                                        val revised = appearance.seriesTotals.toMutableMap()
                                        if (count == null) revised.remove(key) else revised[key] = count
                                        onUpdateAppearance(appearance.copy(seriesTotals = revised))
                                    },
                                )
                            }
                        }
                        if (filteredBooks.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                MobileEmptyState("Brak książek", "Zmień wyszukiwanie lub filtry albo dodaj książkę.")
                            }
                        } else {
                            items(filteredBooks, key = { it.id }) { book ->
                                MobileBookTile(
                                    book = book,
                                    onClick = {
                                        recordQuery(if (page == PhonePage.HOME) homeQuery else catalogQuery)
                                        onOpenBook(book.id)
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        quickBookId = book.id
                                    },
                                )
                            }
                        }
                    }
                }
            }
            PhonePage.STATS -> Box(
                Modifier.fillMaxSize().padding(padding).padding(16.dp),
            ) { LibraryStatsView(books, Modifier.fillMaxSize()) }
            PhonePage.SETTINGS -> AppearanceSettingsPanel(
                appearance = appearance,
                repository = repository,
                onChange = onUpdateAppearance,
                syncStatus = autoSyncStatus,
                lastSuccessfulSyncAt = lastSuccessfulSyncAt,
                hostSupported = hostSupported,
                hostStatus = hostStatus,
                hostActive = hostActive,
                onSyncNow = onSyncNow,
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            )
            PhonePage.PROFILE -> Box(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                MobileEmptyState("Profil", "Miejsce na profil użytkownika. Konta i logowanie dodamy później.")
            }
            PhonePage.BOOKCASE -> Box(
                Modifier.fillMaxSize().padding(padding).padding(16.dp),
            ) { VirtualBookcaseView(books, collections, onOpenBook, Modifier.fillMaxSize()) }
            PhonePage.REVIEW -> Box(
                Modifier.fillMaxSize().padding(padding).padding(16.dp),
            ) { LibraryQualityPanel(books, onOpenBook, onAcceptMetadataSuggestion, Modifier.fillMaxSize()) }
        }
        }
        }
        if (page == PhonePage.HOME || page == PhonePage.CATALOG) {
            LibraryArcAddMenu(
                expanded = addMenu,
                onExpandedChange = { addMenu = it },
                onManual = {
                    addMode = MobileAddMode.MANUAL
                    addingBook = true
                },
                onIsbn = {
                    addMode = MobileAddMode.ISBN
                    addingBook = true
                },
                onPhoto = {
                    addMode = MobileAddMode.COVER
                    addingBook = true
                },
            )
        }
    }
}

@Composable
private fun MobileSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    books: List<LibraryBook>,
    recentQueries: List<String>,
    onRecent: (String) -> Unit,
    onOpenBook: (String) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val suggestions = remember(query, books) {
        if (query.trim().length < 2) emptyList()
        else books.filter { fuzzyBookMatch(it, query) }.take(4)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            placeholder = { Text(placeholder, maxLines = 1) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Wyczyść wyszukiwanie")
                    }
                }
            },
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        )
        AnimatedVisibility(
            visible = focused && query.isBlank() && recentQueries.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                recentQueries.forEach { phrase ->
                    SuggestionChip(onClick = { onRecent(phrase) }, label = { Text(phrase) })
                }
            }
        }
        AnimatedVisibility(
            visible = focused && query.trim().length >= 2 && suggestions.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column {
                    suggestions.forEachIndexed { index, book ->
                        ListItem(
                            headlineContent = {
                                Text(book.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            supportingContent = {
                                Text(book.authors.joinToString(", ").ifBlank { "Autor nieznany" },
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            leadingContent = {
                                Icon(Icons.Outlined.MenuBook, contentDescription = null)
                            },
                            modifier = Modifier.fillMaxWidth().clickable { onOpenBook(book.id) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                        if (index != suggestions.lastIndex) HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileCategoryTile(category: PhoneCategory, count: Int, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(140.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = category.icon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    when (category) {
                        PhoneCategory.ALL -> "Wszystkie"
                        PhoneCategory.WISHLIST -> "Życzenia"
                        PhoneCategory.FINISHED -> "Przeczytane"
                        PhoneCategory.READING -> "Czytam"
                        PhoneCategory.UNREAD -> "Nieprzeczytane"
                        PhoneCategory.LOANS -> "Wypożyczone"
                        PhoneCategory.SHELVES -> "Półki"
                        PhoneCategory.SERIES -> "Serie"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    count.toString() + " " + when (category) {
                        PhoneCategory.SHELVES -> if (count == 1) "półka" else "półek"
                        PhoneCategory.SERIES -> "serii"
                        else -> if (count == 1) "książka" else "książek"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MobileBookTile(
    book: LibraryBook,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val tileColor by animateColorAsState(
        targetValue = if (book.tracking.readingStatus == ReadingStatus.READING)
            MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.surface,
        label = "Zmiana statusu książki",
    )
    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(
            onClick = onClick, onLongClick = onLongClick,
        ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = tileColor),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().height(150.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (book.primaryEdition != null) {
                    BookCover(book.title, book.primaryEdition!!, Modifier.height(145.dp))
                } else {
                    Icon(
                        Icons.Outlined.MenuBook,
                        contentDescription = "Brak okładki",
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                book.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                book.authors.joinToString(", ").ifBlank { "Autor nieznany" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val status = when {
                book.activeLoans.isNotEmpty() -> "Wypożyczona komuś"
                book.copies.any { it.ownership == CopyOwnership.BORROWED } -> "Pożyczona od kogoś"
                book.tracking.readingStatus == ReadingStatus.FINISHED -> "Przeczytana"
                book.tracking.readingStatus == ReadingStatus.READING -> "Czytam"
                book.tracking.isWishlisted -> "Życzenia"
                book.tracking.readingStatus == ReadingStatus.UNREAD -> "Nieprzeczytana"
                else -> "Odłożona"
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    status,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}


@Composable
private fun MobileSyncStatusCard(
    status: String,
    pendingLocalChanges: Boolean,
    lastSuccessfulSyncAt: Long,
    autoEnabled: Boolean,
    onSyncNow: () -> Unit,
    onOpenSync: () -> Unit,
) {
    val state = when {
        status.contains("konflikt", ignoreCase = true) -> "Wymaga sprawdzenia"
        pendingLocalChanges -> "Zmiany lokalne — oczekują na synchronizację"
        status.startsWith("Połączono:") -> "Zsynchronizowano"
        status.startsWith("Sprawdzam") -> "Trwa synchronizacja"
        status.startsWith("Nie udało") -> "Brak połączenia"
        status.startsWith("Nie ma jeszcze") -> "Nie sparowano"
        autoEnabled -> "Zapis lokalny"
        else -> "Synchronizacja ręczna"
    }
    val busy = status.startsWith("Sprawdzam")
    OutlinedCard(onClick = onOpenSync, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                when {
                    busy -> Icons.Outlined.Sync
                    status.contains("konflikt", ignoreCase = true) -> Icons.Outlined.ErrorOutline
                    status.startsWith("Połączono:") -> Icons.Outlined.CloudDone
                    else -> Icons.Outlined.CloudOff
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f)) {
                Text("Synchronizacja LAN", style = MaterialTheme.typography.titleSmall)
                Text(
                    state,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (lastSuccessfulSyncAt > 0L) {
                    Text(
                        "Ostatnia pełna: " + formatLoanDate(lastSuccessfulSyncAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                IconButton(onClick = onSyncNow) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Synchronizuj teraz")
                }
            }
        }
    }
}

@Composable
private fun MobileToolRow(title: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(title) },
            leadingContent = { Icon(icon, contentDescription = null) },
            trailingContent = { Icon(Icons.Outlined.ChevronRight, contentDescription = null) },
        )
    }
}

@Composable
private fun MobileFilterChoices(
    choices: List<String>,
    selected: String?,
    onSelected: (String?) -> Unit,
) {
    if (choices.isEmpty()) {
        Text("Brak zapisanych pozycji.", style = MaterialTheme.typography.bodySmall)
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(selected = selected == null, onClick = { onSelected(null) }, label = { Text("Wszystkie") })
        choices.forEach { choice ->
            FilterChip(
                selected = selected.equals(choice, ignoreCase = true),
                onClick = { onSelected(choice) },
                label = { Text(choice) },
            )
        }
    }
}

@Composable
private fun MobileEmptyState(title: String, description: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.MenuBook, contentDescription = null,
            modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary,
        )
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
