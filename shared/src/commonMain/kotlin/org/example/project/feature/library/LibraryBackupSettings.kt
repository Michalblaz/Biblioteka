package org.example.project.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.project.core.backup.createLibraryBackup
import org.example.project.core.backup.restoreLibraryBackup
import org.example.project.core.backup.rememberBackupOpenPicker
import org.example.project.core.backup.rememberBackupSavePicker
import org.example.project.core.database.LibraryRepository
import org.example.project.core.designsystem.LibraryColors

@Composable
internal fun LibraryBackupSettings(repository: LibraryRepository) {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    val saveFile = rememberBackupSavePicker(
        onSaved = { message = "Kopia ZIP zapisana. Przechowuj ją w bezpiecznym miejscu." },
        onError = { message = it },
    )
    val openFile = rememberBackupOpenPicker(
        onOpened = { pending = it },
        onError = { message = it },
    )
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) pending = null },
            title = { Text("Przywrócić dane z kopii ZIP?") },
            text = {
                Text(
                    "Kopia zostanie scalona z obecną biblioteką. Brakujące książki, " +
                    "półki, egzemplarze, pożyczki i okładki zostaną zaimportowane. " +
                    "Rozbieżne istniejące książki nie zostaną nadpisane bez decyzji — " +
                    "mogą powstać konflikty synchronizacji. " +
                    "Przed importem zalecamy wyeksportować obecną bibliotekę."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        val bytes = pending ?: return@TextButton
                        busy = true
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    restoreLibraryBackup(repository, bytes)
                                }
                                message = "Przywrócono: +" + result.newBooks + " książek, " +
                                    result.updatedBooks + " aktualizacji, +" +
                                    result.newCollections + " półek, " +
                                    result.importedImages + " zdjęć. Konflikty: " +
                                    result.conflicts + "."
                            } catch (e: Exception) {
                                message = "Nie udało się przywrócić kopii: " +
                                    (e.message ?: "nieprawidłowe archiwum")
                            } finally {
                                busy = false
                                pending = null
                            }
                        }
                    },
                ) { Text("Importuj i scal") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { pending = null }) { Text("Anuluj") }
            },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Kopie bezpieczeństwa", style = MaterialTheme.typography.titleLarge,
            color = LibraryColors.Paper)
        Text(
            "Zapisz książki, wydania, egzemplarze, historie wypożyczeń, kolekcje i " +
                "lokalne okładki w jednym pliku ZIP. Kopia nie zawiera kluczy LAN " +
                "ani haseł. Plik nie jest szyfrowany — chroń go przed osobami trzecimi.",
            fontSize = 12.sp, color = LibraryColors.Muted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            val bytes = withContext(Dispatchers.IO) {
                                createLibraryBackup(repository)
                            }
                            saveFile(bytes)
                            message = "Gotowa kopia (" + bytes.size / 1024 + " KB). Wybierz miejsce zapisu."
                        } catch (e: Exception) {
                            message = "Nie udało się przygotować kopii: " +
                                (e.message ?: "błąd eksportu")
                        } finally { busy = false }
                    }
                },
            ) { Text("Eksportuj ZIP") }
            OutlinedButton(enabled = !busy, onClick = openFile) {
                Text("Przywróć z ZIP")
            }
        }
        if (message.isNotBlank()) {
            Text(message, fontSize = 12.sp, color = LibraryColors.Muted)
        }
        Text(
            "Przywracanie nie usuwa książek, których nie ma w archiwum. " +
                "Sparowane urządzenia, ustawienia wyglądu i klucze sesji pozostają lokalne.",
            fontSize = 11.sp, color = LibraryColors.Muted,
        )
    }
}
