package org.example.project.feature.library

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.project.core.database.LibraryRepository
import org.example.project.core.sync.*

/** A manual-first LAN connection: no cloud and no unattended network listener. */
@Composable
fun LanSyncDialog(repository: LibraryRepository, onDismiss: () -> Unit) {
    val host = remember(repository) { createLanServer(repository) }
    val scope = rememberCoroutineScope()
    var hosting by remember { mutableStateOf(false) }
    var remoteIp by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    DisposableEffect(host) {
        onDispose { host?.stop() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Synchronizacja LAN — etap 1") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Komputer i telefon muszą być podłączone do tej samej sieci Wi-Fi/LAN. " +
                        "Nowe książki i półki są dopisywane na obu urządzeniach. " +
                        "Istniejące rekordy nigdy nie są automatycznie zastępowane.",
                    fontSize = 12.sp,
                )
                if (host != null) {
                    Text("1. Uruchom udostępnianie na Windows",
                        style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Podłącz telefon do tego samego routera. W zaporze Windows zezwól " +
                            "Bibliotece na prywatną sieć, jeśli system o to zapyta.",
                        fontSize = 12.sp,
                    )
                    OutlinedButton(onClick = {
                        try {
                            if (hosting) {
                                host.stop()
                                hosting = false
                                message = "Udostępnianie zatrzymane."
                            } else {
                                host.start()
                                hosting = true
                                message = "Komputer jest gotowy na połączenie telefonu."
                            }
                        } catch (e: Exception) {
                            message = "Nie można uruchomić serwera: " + (e.message ?: "port zajęty")
                        }
                    }) {
                        Text(if (hosting) "Zatrzymaj udostępnianie" else "Uruchom na komputerze")
                    }
                    if (hosting) {
                        Text("Adres komputera (port " + LAN_SYNC_PORT + "):",
                            style = MaterialTheme.typography.labelLarge)
                        SelectionContainer {
                            Text(host.addresses.joinToString(" · ").ifBlank {
                                "Nie znaleziono adresu LAN. Sprawdź polecenie ipconfig."
                            })
                        }
                        Text("Tajny kod tej sesji (wprowadź na telefonie):",
                            style = MaterialTheme.typography.labelLarge)
                        SelectionContainer { Text(host.secret, color = MaterialTheme.colorScheme.primary) }
                        Text("Kod zmienia się po ponownym otwarciu okna. Nie udostępniaj go obcym.",
                            fontSize = 11.sp)
                    }
                }

                Text(if (host == null) "Połącz telefon z komputerem" else "2. Połącz to urządzenie",
                    style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = remoteIp, onValueChange = { remoteIp = it },
                    label = { Text("Adres IPv4 komputera (np. 192.168.1.12)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = secret, onValueChange = { secret = it.trim() },
                    label = { Text("Kod z aplikacji na komputerze (32 znaki)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    enabled = !busy && isPrivateLanAddress(remoteIp.trim()) &&
                        secret.length == 32 && secret.all { it in "0123456789abcdefABCDEF" },
                    onClick = {
                        scope.launch {
                            busy = true
                            message = "Łączenie z komputerem..."
                            try {
                                val data = SyncSnapshot(repository.books.value, repository.collections.value)
                                val replyText = withContext(Dispatchers.IO) {
                                    requestLanExchange(remoteIp.trim(), secret, encodeSyncSnapshot(data))
                                }
                                val reply = decodeSyncReply(replyText)
                                val imported = withContext(Dispatchers.IO) {
                                    repository.importMissingFromLan(reply.snapshot)
                                }
                                message =
                                    "Gotowe. Komputer dodał " + reply.serverImportedBooks + " książek " +
                                    "i " + reply.serverImportedCollections + " półek; to urządzenie dodało " +
                                    imported.importedBooks + " książek i " + imported.importedCollections +
                                    " półek. Istniejące rekordy pozostają bez zmian."
                            } catch (e: Exception) {
                                message = "Nie udało się połączyć: " +
                                    (e.message ?: "Sprawdź adres IP, kod i zaporę Windows")
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text(if (busy) "Synchronizowanie..." else "Wymień nowe książki i półki") }
                if (message.isNotBlank()) {
                    Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
                Text(
                    "W tej wersji lokalne zdjęcia okładek i edycje już istniejących " +
                        "książek nie są jeszcze wymieniane. Nie ma też synchronizacji usuwania. " +
                        "Treść pakietów jest szyfrowana, ale korzystaj wyłącznie z zaufanej sieci prywatnej.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Zamknij") } },
    )
}
