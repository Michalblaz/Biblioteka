package org.example.project

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import org.example.project.core.audio.LibraryAudioMode
import org.example.project.core.audio.createLibraryAudioPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.project.core.database.LibraryRepository
import org.example.project.core.database.newRecordId
import org.example.project.core.database.currentTimeMillis
import org.example.project.core.media.readLibraryImage
import org.example.project.core.catalog.safeGoogleCoverUrl
import org.example.project.core.catalog.IsbnLookupResult
import org.example.project.core.media.saveLibraryImage
import org.example.project.core.designsystem.BibliotekaTheme
import org.example.project.core.settings.LibraryAppearance
import org.example.project.core.settings.DesktopWindowMode
import org.example.project.core.settings.LocalLibraryAppearance
import org.example.project.core.settings.loadLibraryAppearance
import org.example.project.core.settings.storeLibraryAppearance
import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookEdition
import org.example.project.core.model.BookFormData
import org.example.project.core.model.createLibraryBook
import org.example.project.feature.library.enrichedBookForm
import org.example.project.feature.library.enrichmentChanges
import org.example.project.core.model.CoverStyle
import org.example.project.core.model.EditionFormData
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.BookTracking
import org.example.project.feature.library.LibraryScreen
import org.example.project.feature.library.LibraryOpeningSplash
import org.example.project.feature.library.LanSyncDialog
import org.example.project.core.sync.syncTrustedLanComputerOnce
import org.example.project.core.sync.loadPendingSyncFlag
import org.example.project.core.sync.storePendingSyncFlag
import org.example.project.core.sync.loadLastSuccessfulSyncMillis
import org.example.project.core.sync.storeLastSuccessfulSyncMillis
import org.example.project.core.sync.createLanServer

@Composable
fun App(
    repository: LibraryRepository,
    onDesktopWindowModeChanged: (DesktopWindowMode) -> Unit = {},
) {
    val books by repository.books.collectAsState()
    val collections by repository.collections.collectAsState()
    val scope = rememberCoroutineScope()
    var appearance by remember { mutableStateOf(loadLibraryAppearance()) }
    // Snapshot the startup choice: editing preferences later must not replay the intro.
    var openingVisible by remember { mutableStateOf(appearance.showOpeningAnimation) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val currentLifecycle by lifecycleOwner.lifecycle.currentStateAsState()
    val musicPlayer = remember { createLibraryAudioPlayer() }
    DisposableEffect(musicPlayer) {
        onDispose { musicPlayer.close() }
    }
    LaunchedEffect(
        openingVisible,
        appearance.openingMusic,
        appearance.ambientMusic,
        appearance.musicVolume,
        appearance.audioRevision,
        currentLifecycle,
    ) {
        val mode = when {
            !currentLifecycle.isAtLeast(Lifecycle.State.STARTED) -> LibraryAudioMode.SILENT
            appearance.musicVolume == 0 -> LibraryAudioMode.SILENT
            openingVisible && appearance.openingMusic -> LibraryAudioMode.OPENING
            openingVisible -> LibraryAudioMode.SILENT
            appearance.ambientMusic -> LibraryAudioMode.AMBIENT
            else -> LibraryAudioMode.SILENT
        }
        musicPlayer.play(mode, appearance.musicVolume)
    }
    val appearanceSaveLock = remember { Mutex() }
    var openBookId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var syncOpen by remember { mutableStateOf(false) }
    var autoSyncStatus by remember { mutableStateOf("") }
    var lastSuccessfulSyncAt by remember { mutableStateOf(0L) }
    LaunchedEffect(repository) { lastSuccessfulSyncAt = loadLastSuccessfulSyncMillis() }
    var localChangesPending by remember { mutableStateOf(false) }
    var dataRevision by remember { mutableIntStateOf(0) }
    LaunchedEffect(repository) {
        if (loadPendingSyncFlag()) localChangesPending = true
    }
    var syncing by remember { mutableStateOf(false) }
    val lanHost = remember(repository) { createLanServer(repository) }
    var autoHostActive by remember { mutableStateOf(false) }
    var hostStatus by remember { mutableStateOf("") }

    DisposableEffect(lanHost, appearance.autoLanHost) {
        val enabledForThisEffect = appearance.autoLanHost
        if (enabledForThisEffect && lanHost != null) {
            try {
                lanHost.start()
                autoHostActive = true
                hostStatus = "Serwer LAN uruchomiony. Telefon może synchronizować " +
                    "się ze sparowanym komputerem, dopóki Biblioteka jest otwarta."
            } catch (e: Exception) {
                autoHostActive = false
                hostStatus = "Nie można włączyć serwera LAN: " +
                    (e.message ?: "port zajęty")
            }
        } else {
            autoHostActive = false
            hostStatus = if (lanHost == null) "" else "Automatyczny serwer wyłączony."
        }
        onDispose {
            // Capture the setting from this effect's lifetime, not the new value
            // after it changes. Disabling auto-host must close the listener.
            if (enabledForThisEffect) {
                lanHost?.stop()
                autoHostActive = false
            }
        }
    }

    suspend fun performAutoSync() {
        if (syncing || syncOpen) return
        val startedAtRevision = dataRevision
        syncing = true
        autoSyncStatus = "Sprawdzam sparowany komputer..."
        try {
            val result = withContext(Dispatchers.IO) {
                syncTrustedLanComputerOnce(repository)
            }
            autoSyncStatus = if (result == null) "Nie ma jeszcze sparowanego komputera."
                else "Połączono: " + result.host + " • nowych książek: " +
                    result.importedBooks + " • zmian: " + result.updatedBooks +
                    " • zmian półek: " + result.updatedCollections +
                    " • pobranych okładek: " + result.downloadedCovers +
                    (if (result.conflicts + result.collectionConflicts > 0)
                        " • konflikty do sprawdzenia: " +
                            (result.conflicts + result.collectionConflicts) else "")
            if (result != null && result.conflicts == 0 && result.collectionConflicts == 0) {
                lastSuccessfulSyncAt = currentTimeMillis()
                storeLastSuccessfulSyncMillis(lastSuccessfulSyncAt)
                if (startedAtRevision == dataRevision) {
                    localChangesPending = false
                    storePendingSyncFlag(false)
                }
            }
        } catch (e: Exception) {
            autoSyncStatus = "Nie udało się połączyć z komputerem. " +
                (e.message ?: "Sprawdź Wi-Fi i serwer LAN.")
        } finally {
            syncing = false
        }
    }

    LaunchedEffect(appearance.autoLanSync, syncOpen, repository) {
        if (appearance.autoLanSync && !syncOpen) {
            while (isActive) {
                performAutoSync()
                delay(300_000)
            }
        }
    }

    fun markPendingSync() {
        dataRevision++
        localChangesPending = true
        scope.launch { storePendingSyncFlag(true) }
    }

    fun save(trackForSync: Boolean = true, operation: suspend () -> Unit) {
        if (trackForSync) dataRevision++
        scope.launch {
            try {
                withContext(Dispatchers.IO) { operation() }
                if (trackForSync) {
                    // Increment again at commit, since the write may have completed
                    // while an earlier LAN snapshot was already in flight.
                    dataRevision++
                    localChangesPending = true
                    storePendingSyncFlag(true)
                }
            } catch (e: Exception) {
                error = e.message ?: "Nie udało się zapisać zmian."
            }
        }
    }

    // Download supported catalog covers when saving so they remain available offline.
    suspend fun keepCover(url: String?): String? {
        if (url == null) return null
        val supported = url.startsWith("https://covers.openlibrary.org/b/") ||
            safeGoogleCoverUrl(url) == url
        if (!supported) return url
        val image = readLibraryImage(url) ?: return url
        return runCatching { saveLibraryImage(image) }.getOrDefault(url)
    }

    /** Return a real database acknowledgement to the mobile editor. */
    suspend fun addBookConfirmed(form: BookFormData): Boolean {
        return try {
            val book = createLibraryBook(form)
            withContext(Dispatchers.IO) {
                val storedCover = keepCover(form.coverUrl)
                repository.saveBook(
                    book.copy(editions = book.editions.map { it.copy(coverUrl = storedCover) })
                )
            }
            markPendingSync()
            true
        } catch (e: Exception) {
            error = e.message ?: "Nie udało się zapisać książki."
            false
        }
    }

    /** The duplicate chooser must await the actual copy transaction. */
    suspend fun addCopyConfirmed(bookId: String, editionId: String): Boolean {
        return try {
            withContext(Dispatchers.IO) {
                repository.addCopy(
                    bookId, BookCopy(id = newRecordId(), editionId = editionId),
                )
            }
            markPendingSync()
            true
        } catch (e: Exception) {
            error = e.message ?: "Nie udało się dodać egzemplarza."
            false
        }
    }

    /** Add an independent edition without touching the existing edition's metadata. */
    suspend fun addEditionConfirmed(bookId: String, form: EditionFormData): Boolean {
        return try {
            require(form.isValid()) { "Nieprawidłowy ISBN wydania." }
            val book = repository.books.value.firstOrNull { it.id == bookId }
                ?: throw IllegalArgumentException("Książka nie istnieje.")
            val editionId = newRecordId()
            val styles = CoverStyle.entries
            val edition = BookEdition(
                id = editionId,
                publisher = form.publisher.ifBlank { null },
                isbn13 = form.isbn.ifBlank { null },
                publicationYear = form.publicationYear,
                binding = form.binding,
                coverUrl = form.coverUrl,
                placeholderStyle = styles[book.editions.size % styles.size],
            )
            withContext(Dispatchers.IO) {
                repository.addEdition(
                    bookId,
                    edition.copy(coverUrl = keepCover(form.coverUrl)),
                    BookCopy(id = newRecordId(), editionId = editionId),
                )
            }
            markPendingSync()
            true
        } catch (e: Exception) {
            error = e.message ?: "Nie udało się dodać wydania."
            false
        }
    }

    /** Safely apply an approved suggestion to the CURRENT book state. */
    suspend fun acceptMetadataSuggestion(bookId: String, hit: IsbnLookupResult): Boolean {
        return try {
            val updated = withContext(Dispatchers.IO) {
                val current = repository.books.value.firstOrNull { it.id == bookId }
                    ?: throw IllegalArgumentException("Nie znaleziono książki.")
                val proposed = enrichedBookForm(current, hit)
                if (enrichmentChanges(current, proposed).isEmpty()) {
                    false
                } else {
                    repository.updateBookWithPrimaryEdition(
                        bookId, proposed.copy(coverUrl = keepCover(proposed.coverUrl))
                    )
                    true
                }
            }
            if (updated) markPendingSync()
            updated
        } catch (e: Exception) {
            error = e.message ?: "Nie udało się uzupełnić danych książki."
            false
        }
    }

    BibliotekaTheme(appearance.theme) {
        CompositionLocalProvider(LocalLibraryAppearance provides appearance) {
        if (openingVisible) {
            LibraryOpeningSplash(appearance.libraryName) { openingVisible = false }
        } else {
        LibraryScreen(
            books = books,
            collections = collections,
            repository = repository,
            appearance = appearance,
            autoSyncStatus = autoSyncStatus,
            lastSuccessfulSyncAt = lastSuccessfulSyncAt,
            pendingLocalChanges = localChangesPending,
            onLocalEdit = { markPendingSync() },
            hostSupported = lanHost != null,
            hostStatus = hostStatus,
            hostActive = autoHostActive,
            onSyncNow = { scope.launch { performAutoSync() } },
            onUpdateAppearance = { next ->
                if (appearance.desktopWindowMode != next.desktopWindowMode) {
                    onDesktopWindowModeChanged(next.desktopWindowMode)
                }
                appearance = next
                save(trackForSync = false) {
                    appearanceSaveLock.withLock {
                        storeLibraryAppearance(appearance)
                    }
                }
            },
            openBookId = openBookId,
            onOpenBook = { openBookId = it },
            onOpenSync = { syncOpen = true },
            onAddCollection = { name, description ->
                save { repository.addCollection(name, description) }
            },
            onUpdateCollection = { id, name, description ->
                save { repository.updateCollection(id, name, description) }
            },
            onDeleteCollection = { id ->
                save { repository.deleteCollection(id) }
            },
            onSetBookCollections = { bookId, ids ->
                save { repository.setBookCollections(bookId, ids) }
            },
            onBack = { openBookId = null },
            onUpdateTracking = { bookId, tracking ->
                save { repository.setTracking(bookId, tracking) }
            },
            onLendCopy = { bookId, copyId, borrower, days, note ->
                save {
                    val due = days?.let { currentTimeMillis() + it.toLong() * 86_400_000L }
                    repository.lendCopy(bookId, copyId, borrower, due, note)
                }
            },
            onReturnLoan = { bookId, loanId ->
                save { repository.returnLoan(bookId, loanId) }
            },
            onMakeCoverPrimary = { bookId, editionId ->
                save { repository.setPrimaryEdition(bookId, editionId) }
            },
            onAddBook = { form ->
                scope.launch { addBookConfirmed(form) }
            },
            onAddBookConfirmed = { form -> addBookConfirmed(form) },
            onAcceptMetadataSuggestion = { bookId, hit ->
                acceptMetadataSuggestion(bookId, hit)
            },
            onUpdateBook = { bookId, form ->
                save {
                    repository.updateBookWithPrimaryEdition(
                        bookId, form.copy(coverUrl = keepCover(form.coverUrl))
                    )
                }
            },
            onDeleteBook = { bookId ->
                save { repository.deleteBook(bookId) }
            },
            onAddEdition = { bookId, form ->
                scope.launch { addEditionConfirmed(bookId, form) }
            },
            onAddEditionConfirmed = { bookId, form -> addEditionConfirmed(bookId, form) },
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
                                coverUrl = keepCover(form.coverUrl),
                            ),
                        )
                    }
                }
            },
            onDeleteEdition = { bookId, editionId ->
                save { repository.deleteEdition(bookId, editionId) }
            },
            onAddCopy = { bookId, editionId ->
                scope.launch { addCopyConfirmed(bookId, editionId) }
            },
            onAddCopyConfirmed = { bookId, editionId ->
                addCopyConfirmed(bookId, editionId)
            },
            onDeleteCopy = { bookId, copyId ->
                save { repository.deleteCopy(bookId, copyId) }
            },
        )
        }

        if (!openingVisible && syncOpen) {
            LanSyncDialog(
                repository,
                onDismiss = { syncOpen = false },
                externalHost = lanHost,
                managedHost = autoHostActive && appearance.autoLanHost,
            )
        }
        if (!openingVisible && error != null) {
            AlertDialog(
                onDismissRequest = { error = null },
                title = { Text("Błąd zapisu") },
                text = { Text(error.orEmpty()) },
                confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
            )
        }
          }
    }
}
