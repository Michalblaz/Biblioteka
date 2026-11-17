package org.example.project.feature.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.project.core.designsystem.LibraryColors
import org.example.project.core.audio.LibraryAudioMode
import org.example.project.core.audio.rememberUserAudioPicker
import org.example.project.core.audio.storeUserAudio
import org.example.project.core.audio.hasUserAudio
import org.example.project.core.audio.removeUserAudio
import org.example.project.core.designsystem.LibraryVisualTheme
import org.example.project.core.designsystem.paletteFor
import org.example.project.core.media.readLibraryImage
import org.example.project.core.media.rememberLibraryCoverPicker
import org.example.project.core.media.saveLibraryImage
import org.example.project.core.settings.LibraryAppearance
import org.example.project.core.settings.DesktopWindowMode
import org.example.project.core.settings.isDesktopPlatform
import org.example.project.core.database.LibraryRepository
import org.example.project.core.model.formatLoanDate
import org.example.project.core.backup.LibraryBackupArchive
import org.example.project.core.backup.createLibraryBackupZip
import org.example.project.core.backup.readLibraryBackupZip
import org.example.project.core.backup.importLibraryBackup
import org.example.project.core.backup.rememberLibraryBackupExporter
import org.example.project.core.backup.rememberLibraryBackupImporter
import org.jetbrains.compose.resources.decodeToImageBitmap

@Composable
internal fun UserAppearanceImage(
    reference: String?,
    description: String,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val image by produceState<ImageBitmap?>(null, reference) {
        value = withContext(Dispatchers.IO) {
            runCatching { reference?.let { readLibraryImage(it) }?.decodeToImageBitmap() }
                .getOrNull()
        }
    }
    if (image != null) {
        Image(
            bitmap = image!!,
            contentDescription = description,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}

@Composable
internal fun AppearanceSettingsPanel(
    appearance: LibraryAppearance,
    onChange: (LibraryAppearance) -> Unit,
    syncStatus: String,
    lastSuccessfulSyncAt: Long = 0L,
    hostSupported: Boolean,
    hostStatus: String,
    hostActive: Boolean,
    onSyncNow: () -> Unit,
    repository: LibraryRepository,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf<String?>(null) }
    var backupBusy by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf("") }
    var pendingBackup by remember { mutableStateOf<LibraryBackupArchive?>(null) }

    val exportToFile = rememberLibraryBackupExporter(
        onSaved = { backupStatus = "Kopia zapisana pomyślnie." },
        onError = { backupStatus = it },
    )
    val importFromFile = rememberLibraryBackupImporter(
        onLoaded = { data ->
            scope.launch {
                backupBusy = true
                try {
                    val archive = withContext(Dispatchers.IO) { readLibraryBackupZip(data) }
                    pendingBackup = archive
                } catch (e: Exception) {
                    backupStatus = e.message ?: "Nie można odczytać archiwum"
                } finally {
                    backupBusy = false
                }
            }
        },
        onError = { backupStatus = it },
    )
    if (pendingBackup != null) {
        val archive = pendingBackup!!
        AlertDialog(
            onDismissRequest = { if (!backupBusy) pendingBackup = null },
            title = { Text("Potwierdź import kopii") },
            text = {
                Text(
                    "Archiwum zawiera " + archive.snapshot.books.size + " książek, " +
                        archive.snapshot.collections.size + " półek oraz " +
                        archive.images.size + " okładek. Import scala dane, a konflikty " +
                        "z istniejącymi książkami pozostawia do rozstrzygnięcia. " +
                        "Nie zastąpi całej bieżącej bazy. Kontynuować?"
                )
            },
            confirmButton = {
                TextButton(enabled = !backupBusy, onClick = {
                    backupBusy = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) {
                                importLibraryBackup(repository, archive)
                            }
                            backupStatus = "Dodano " + result.imported.importedBooks +
                                " książek, " + result.imported.importedCollections +
                                " półek; odtworzono " + result.imagesRestored +
                                " plików. Konfliktów: " +
                                (result.imported.conflictingTitles.size +
                                 result.imported.conflictingCollections.size) + "."
                        } catch (e: Exception) {
                            backupStatus = e.message ?: "Nie udało się zaimportować kopii"
                        } finally {
                            backupBusy = false
                            pendingBackup = null
                        }
                    }
                }) { Text("Importuj") }
            },
            dismissButton = {
                TextButton(enabled = !backupBusy, onClick = { pendingBackup = null }) {
                    Text("Anuluj")
                }
            },
        )
    }
    var audioError by remember { mutableStateOf<String?>(null) }
    var audioBusy by remember { mutableStateOf(false) }
    fun registerAudio(mode: LibraryAudioMode, bytes: ByteArray) {
        scope.launch {
            audioBusy = true
            audioError = null
            try {
                withContext(Dispatchers.IO) { storeUserAudio(mode, bytes) }
                onChange(appearance.copy(audioRevision = appearance.audioRevision + 1))
            } catch (e: Exception) {
                audioError = e.message ?: "Nie udało się zapisać WAV"
            } finally {
                audioBusy = false
            }
        }
    }
    val pickOpening = rememberUserAudioPicker(
        onPicked = { registerAudio(LibraryAudioMode.OPENING, it) },
        onError = { audioError = it },
    )
    val pickAmbient = rememberUserAudioPicker(
        onPicked = { registerAudio(LibraryAudioMode.AMBIENT, it) },
        onError = { audioError = it },
    )

    val backgroundPicker = rememberLibraryCoverPicker(
        onPicked = { bytes ->
            scope.launch {
                loading = "tła"
                try {
                    val ref = withContext(Dispatchers.IO) { saveLibraryImage(bytes) }
                    onChange(appearance.copy(backgroundRef = ref))
                } catch (e: Exception) {
                    error = e.message ?: "Nie udało się zapisać tła"
                } finally {
                    loading = null
                }
            }
        },
        onError = { error = it },
    )
    val emblemPicker = rememberLibraryCoverPicker(
        onPicked = { bytes ->
            scope.launch {
                loading = "ikony"
                try {
                    val ref = withContext(Dispatchers.IO) { saveLibraryImage(bytes) }
                    onChange(appearance.copy(emblemRef = ref))
                } catch (e: Exception) {
                    error = e.message ?: "Nie udało się zapisać ikony"
                } finally {
                    loading = null
                }
            }
        },
        onError = { error = it },
    )

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Kopia zapasowa", style = MaterialTheme.typography.titleLarge,
            color = LibraryColors.Paper)
        Text("Eksportuj książki i okładki do pliku ZIP lub przywróć je z kopii. " +
            "Dane parowania nie są kopiowane.",
            color = LibraryColors.Muted, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !backupBusy, onClick = {
                backupBusy = true
                scope.launch {
                    try {
                        val data = withContext(Dispatchers.IO) {
                            createLibraryBackupZip(repository.exportSyncSnapshot())
                        }
                        exportToFile(data)
                        backupStatus = "Wybierz miejsce zapisania archiwum ZIP."
                    } catch (e: Exception) {
                        backupStatus = e.message ?: "Nie można utworzyć archiwum"
                    } finally {
                        backupBusy = false
                    }
                }
            }) { Text("Eksportuj ZIP") }
            OutlinedButton(enabled = !backupBusy, onClick = importFromFile) {
                Text("Importuj ZIP")
            }
        }
        if (backupBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (backupStatus.isNotBlank()) {
            Text(backupStatus, color = LibraryColors.Muted, fontSize = 12.sp)
        }
        HorizontalDivider()
        Text("Synchronizacja LAN", style = MaterialTheme.typography.titleLarge,
            color = LibraryColors.Paper)
        if (hostSupported) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = appearance.autoLanHost,
                    onCheckedChange = { onChange(appearance.copy(autoLanHost = it)) },
                )
                Text("Automatycznie uruchamiaj serwer LAN na Windowsie",
                    color = LibraryColors.Paper, fontSize = 13.sp)
            }
            Text("Używaj tylko w zaufanej sieci. Serwer działa, gdy aplikacja jest otwarta.",
                color = LibraryColors.Muted, fontSize = 11.sp)
            Text(
                if (hostActive) "● Serwer włączony" else hostStatus,
                color = if (hostActive) LibraryColors.Success else LibraryColors.Muted,
                fontSize = 12.sp,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = appearance.autoLanSync,
                onCheckedChange = { onChange(appearance.copy(autoLanSync = it)) },
            )
            Text("Automatycznie synchronizuj ze sparowanym komputerem",
                color = LibraryColors.Paper, fontSize = 13.sp)
        }
        Text("Synchronizacja co 5 minut, gdy obie aplikacje są otwarte.",
            fontSize = 12.sp, color = LibraryColors.Muted)
        OutlinedButton(onClick = onSyncNow) { Text("Sprawdź sparowany komputer teraz") }
        if (syncStatus.isNotBlank()) {
            Text(syncStatus, fontSize = 12.sp, color = LibraryColors.Muted)
        }
        Text(
            if (lastSuccessfulSyncAt > 0L)
                "Ostatnia pełna synchronizacja: " + formatLoanDate(lastSuccessfulSyncAt)
            else "Brak potwierdzonej pełnej synchronizacji na tym urządzeniu.",
            fontSize = 12.sp, color = LibraryColors.Muted,
        )
        Text("W razie konfliktu użyj ekranu parowania i rozstrzygania zmian. " +
            "Kopia ZIP jest dostępna wyżej, również bez połączenia LAN.",
            fontSize = 11.sp, color = LibraryColors.Muted)
        HorizontalDivider()
        if (isDesktopPlatform()) {
            Text("Tryb wyświetlania na komputerze",
                style = MaterialTheme.typography.titleLarge, color = LibraryColors.Paper)
            Text("Wybierz sposób wyświetlania aplikacji.",
                color = LibraryColors.Muted, fontSize = 12.sp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = appearance.desktopWindowMode == DesktopWindowMode.FULLSCREEN,
                        onClick = {
                            onChange(appearance.copy(desktopWindowMode = DesktopWindowMode.FULLSCREEN))
                        },
                    )
                    Text("Pełny ekran (domyślnie)", color = LibraryColors.Paper)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = appearance.desktopWindowMode == DesktopWindowMode.WINDOWED,
                        onClick = {
                            onChange(appearance.copy(desktopWindowMode = DesktopWindowMode.WINDOWED))
                        },
                    )
                    Text("Okno", color = LibraryColors.Paper)
                }
            }
            Text("F11: tymczasowo przełącz tryb ekranu; Esc: wyjdź z pełnego ekranu.",
                color = LibraryColors.Muted, fontSize = 11.sp)
            HorizontalDivider()
        }
        Text("Nazwa mojej biblioteki", style = MaterialTheme.typography.titleLarge,
            color = LibraryColors.Paper)
        Text("Pusta nazwa oznacza brak napisu podczas uruchamiania.",
            color = LibraryColors.Muted, fontSize = 12.sp)
        var nameDraft by remember(appearance.libraryName) { mutableStateOf(appearance.libraryName) }
        OutlinedTextField(
            value = nameDraft,
            onValueChange = { nameDraft = it.take(64) },
            label = { Text("Nazwa biblioteki") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = nameDraft.trim() != appearance.libraryName,
                onClick = { onChange(appearance.copy(libraryName = nameDraft.trim())) },
            ) { Text("Zapisz nazwę") }
            if (appearance.libraryName.isNotEmpty()) {
                OutlinedButton(onClick = {
                    nameDraft = ""
                    onChange(appearance.copy(libraryName = ""))
                }) { Text("Usuń nazwę") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = appearance.showOpeningAnimation,
                onCheckedChange = { onChange(appearance.copy(showOpeningAnimation = it)) },
            )
            Text("Pokazuj animację książki i motyli przy uruchamianiu",
                color = LibraryColors.Paper, fontSize = 13.sp)
        }
        HorizontalDivider()
        Text("Dźwięk", style = MaterialTheme.typography.titleLarge, color = LibraryColors.Paper)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = appearance.openingMusic,
                onCheckedChange = { onChange(appearance.copy(openingMusic = it)) },
            )
            Text("Dźwięk otwierania książki", color = LibraryColors.Paper)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = appearance.ambientMusic,
                onCheckedChange = { onChange(appearance.copy(ambientMusic = it)) },
            )
            Text("Cicha muzyka w bibliotece", color = LibraryColors.Paper)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = pickOpening, enabled = !audioBusy) {
                Text(if (hasUserAudio(LibraryAudioMode.OPENING)) "Zmień dźwięk startowy" else "Wybierz dźwięk startowy")
            }
            if (hasUserAudio(LibraryAudioMode.OPENING)) {
                TextButton(enabled = !audioBusy, onClick = {
                    removeUserAudio(LibraryAudioMode.OPENING)
                    onChange(appearance.copy(audioRevision = appearance.audioRevision + 1))
                }) { Text("Przywróć") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = pickAmbient, enabled = !audioBusy) {
                Text(if (hasUserAudio(LibraryAudioMode.AMBIENT)) "Zmień lofi" else "Wybierz lofi")
            }
            if (hasUserAudio(LibraryAudioMode.AMBIENT)) {
                TextButton(enabled = !audioBusy, onClick = {
                    removeUserAudio(LibraryAudioMode.AMBIENT)
                    onChange(appearance.copy(audioRevision = appearance.audioRevision + 1))
                }) { Text("Przywróć") }
            }
        }
        if (audioError != null) Text(audioError.orEmpty(),
            color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Text("Pliki WAV: mono, 16 kHz.", color = LibraryColors.Muted, fontSize = 11.sp)
        Text("Głośność: " + appearance.musicVolume + "%",
            color = LibraryColors.Paper, fontSize = 13.sp)
        Slider(
            value = appearance.musicVolume.toFloat(),
            onValueChange = { onChange(appearance.copy(musicVolume = it.toInt())) },
            valueRange = 0f..100f,
            steps = 19,
        )
        HorizontalDivider()
        Text("Motyw kolorystyczny", style = MaterialTheme.typography.titleLarge, color = LibraryColors.Paper)
        LibraryVisualTheme.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { option ->
                    val palette = paletteFor(option)
                    val selected = appearance.theme == option
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(palette.panel)
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) palette.accent else palette.outline,
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { onChange(appearance.copy(theme = option)) }
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(palette.ink, palette.accent, palette.elevated, palette.success).forEach {
                                Box(Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(it))
                            }
                        }
                        Text(option.displayName, color = palette.paper, fontSize = 13.sp)
                        Text(if (selected) "✓ Wybrany" else "Wybierz",
                            color = palette.accent, fontSize = 11.sp)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        HorizontalDivider()
        Text("Własne zdjęcie jako tło", style = MaterialTheme.typography.titleLarge,
            color = LibraryColors.Paper)
        Text("Wybierz PNG, JPG lub WebP (maks. 8 MB). Ciemna warstwa poprawia czytelność.",
            fontSize = 12.sp, color = LibraryColors.Muted)
        if (appearance.backgroundRef != null) {
            Box(Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(12.dp))
                .background(LibraryColors.Panel)) {
                UserAppearanceImage(appearance.backgroundRef, "Podgląd tła", Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Color.Black.copy(
                    alpha = appearance.backgroundDim / 100f)))
                Text("Tak będzie wyglądać tło", Modifier.align(Alignment.Center),
                    color = Color.White)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = loading == null, onClick = backgroundPicker) {
                Text(if (loading == "tła") "Zapisywanie..." else "Wybierz zdjęcie")
            }
            if (appearance.backgroundRef != null) {
                OutlinedButton(onClick = { onChange(appearance.copy(backgroundRef = null)) }) {
                    Text("Usuń tło")
                }
            }
        }
        Text("Przyciemnienie tła: " + appearance.backgroundDim + "%",
            color = LibraryColors.Paper)
        Slider(
            value = appearance.backgroundDim.toFloat(),
            onValueChange = { onChange(appearance.copy(backgroundDim = it.toInt())) },
            valueRange = 30f..95f,
        )

        HorizontalDivider()
        Text("Własna ikona Biblioteki", style = MaterialTheme.typography.titleLarge,
            color = LibraryColors.Paper)
        if (appearance.emblemRef != null) {
            Box(Modifier.size(95.dp).clip(RoundedCornerShape(16.dp))
                .background(LibraryColors.Panel)) {
                UserAppearanceImage(appearance.emblemRef, "Własna ikona",
                    Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = loading == null, onClick = emblemPicker) {
                Text(if (loading == "ikony") "Zapisywanie..." else "Wybierz ikonę")
            }
            if (appearance.emblemRef != null) {
                OutlinedButton(onClick = { onChange(appearance.copy(emblemRef = null)) }) {
                    Text("Przywróć domyślną")
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = appearance.useEmblemOnMissingCovers,
                enabled = appearance.emblemRef != null,
                onCheckedChange = {
                    onChange(appearance.copy(useEmblemOnMissingCovers = it))
                },
            )
            Text("Używaj ikony na książkach bez okładki", color = LibraryColors.Paper,
                fontSize = 13.sp)
        }
        Text("Ikona systemowa pozostaje bez zmian.",
            fontSize = 11.sp, color = LibraryColors.Muted)
        OutlinedButton(onClick = { onChange(LibraryAppearance()) }) {
            Text("Przywróć wszystkie ustawienia wyglądu")
        }
        if (error != null) {
            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
    }
}
