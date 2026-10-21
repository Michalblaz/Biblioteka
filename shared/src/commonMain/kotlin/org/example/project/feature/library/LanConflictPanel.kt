package org.example.project.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.example.project.core.database.LibraryRepository
import org.example.project.core.sync.SyncConflict
import org.example.project.core.sync.SyncConflictChoice

/**
 * Every choice requires explicit confirmation. Keeping local produces an
 * optimistic conditional override for the next connection, never an unconditional write.
 */
@Composable
internal fun LanConflictPanel(
    repository: LibraryRepository,
    conflicts: List<SyncConflict>,
    disabled: Boolean,
    onMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Pair<SyncConflict, SyncConflictChoice>?>(null) }
    var applying by remember { mutableStateOf(false) }
    val chosen = pending
    if (chosen != null) {
        val conflict = chosen.first
        val choice = chosen.second
        AlertDialog(
            onDismissRequest = { if (!applying) pending = null },
            title = { Text("Potwierdź rozwiązanie konfliktu") },
            text = {
                Text(
                    when (choice) {
                        SyncConflictChoice.KEEP_LOCAL ->
                            "Zachowasz stan tej książki na aktualnym urządzeniu. " +
                                "Przy kolejnej synchronizacji druga strona zostanie zastąpiona " +
                                "TYLKO jeśli nie zmieniła się od wykrycia konfliktu. " +
                                "Dotyczy to również świadomie usuniętych książek."
                        SyncConflictChoice.USE_REMOTE ->
                            "Stan lokalny zostanie zastąpiony wersją z drugiego urządzenia. " +
                                "Jeśli tam książkę usunięto, zostanie usunięta także tutaj. " +
                                "Operacja może usunąć lokalne edycje i historię wypożyczeń.",
                    },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !applying,
                    onClick = {
                        applying = true
                        scope.launch {
                            try {
                                repository.resolveSyncConflict(conflict.bookId, choice)
                                onMessage(
                                    if (choice == SyncConflictChoice.KEEP_LOCAL)
                                        "Wybrano wersję lokalną. Uruchom synchronizację ponownie, " +
                                            "aby przekazać decyzję komputerowi/telefonowi."
                                    else "Zastosowano wersję z drugiego urządzenia."
                                )
                            } catch (e: Exception) {
                                onMessage("Nie udało się rozwiązać konfliktu: " +
                                    (e.message ?: "spróbuj ponownie po synchronizacji"))
                            } finally {
                                applying = false
                                pending = null
                            }
                        }
                    },
                ) { Text("Potwierdź") }
            },
            dismissButton = {
                TextButton(enabled = !applying, onClick = { pending = null }) {
                    Text("Anuluj")
                }
            },
        )
    }

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Konflikty synchronizacji (" + conflicts.size + ")",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            "Żadnej z tych książek nie zastąpiono automatycznie. " +
                "Wybierz, która wersja ma zostać zachowana.",
            fontSize = 12.sp,
        )
        conflicts.forEach { conflict ->
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Lokalnie: " + (if (conflict.localDeleted) "usunięta"
                        else conflict.localTitle ?: "brak książki"),
                    fontSize = 12.sp,
                )
                Text(
                    "Drugie urządzenie: " + (if (conflict.remoteDeleted) "usunięta"
                        else conflict.remoteTitle ?: "brak książki"),
                    fontSize = 12.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !disabled && !applying,
                        onClick = { pending = conflict to SyncConflictChoice.KEEP_LOCAL },
                    ) { Text("Zachowaj moją", fontSize = 11.sp) }
                    OutlinedButton(
                        enabled = !disabled && !applying,
                        onClick = { pending = conflict to SyncConflictChoice.USE_REMOTE },
                    ) { Text("Użyj zdalnej", fontSize = 11.sp) }
                }
            }
        }
    }
}
