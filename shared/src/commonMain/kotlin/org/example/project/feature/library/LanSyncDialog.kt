package org.example.project.feature.library

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.Card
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
    var remoteIp by remember { mutableStateOf(loadLastLanHostIp()) }
    var qrIp by remember(host) { mutableStateOf(host?.addresses?.firstOrNull().orEmpty()) }
    var discovered by remember { mutableStateOf<List<DiscoveredLanHost>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var secret by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val conflicts by repository.syncConflicts.collectAsState()
    val scanQr = rememberLanQrScanner(
        onScanned = { content ->
            val parsed = parseLanPairingCode(content)
            if (parsed != null) {
                remoteIp = parsed.ip
                secret = parsed.secret
                message = "Kod QR odczytany. Możesz uruchomić synchronizację."
            } else {
                message = "Niepoprawny kod QR."
            }
        },
        onError = { message = it },
    )

    DisposableEffect(host) {
        onDispose { host?.stop() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Synchronizacja LAN — parowanie") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Synchronizacja LAN przenosi nowe książki, okładki i zmiany istniejących " +
                        "książek. Gdy oba urządzenia zmieniły tę samą książkę, " +
                        "aplikacja zachowa obie lokalne wersje i pokaże konflikt.",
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
                        Text("Skanowanie QR na telefonie (wybierz właściwy adres, jeśli masz kilka):",
                            fontSize = 12.sp)
                        if (host.addresses.size > 1) {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                host.addresses.forEach { address ->
                                    FilterChip(
                                        selected = qrIp == address,
                                        onClick = { qrIp = address },
                                        label = { Text(address) },
                                    )
                                }
                            }
                        }
                        if (isPrivateLanAddress(qrIp)) {
                            LanPairingQrCode(qrIp, host.secret)
                        }
                        Text(
                            "Kod QR zawiera tajny klucz tej sesji. Nie pokazuj go nieznajomym. " +
                                "Zamknięcie okna wyłącza serwer.",
                            fontSize = 11.sp,
                        )
                    }
                }

                Text(if (host == null) "Połącz telefon z komputerem" else "2. Połącz to urządzenie",
                    style = MaterialTheme.typography.titleSmall)
                if (scanQr != null) {
                    Button(onClick = scanQr) { Text("Skanuj kod QR z komputera") }
                }
                OutlinedButton(
                    enabled = !searching,
                    onClick = {
                        scope.launch {
                            searching = true
                            try {
                                discovered = discoverLanHosts()
                                message = if (discovered.isEmpty())
                                    "Nie wykryto komputera. Możesz wpisać IP ręcznie; " +
                                        "sprawdź zaporę Windows i sieć Wi-Fi."
                                else "Znaleziono komputerów: " + discovered.size +
                                    ". Wybierz komputer i podaj kod sesji albo zeskanuj QR."
                                if (discovered.size == 1) remoteIp = discovered.first().ip
                            } catch (e: Exception) {
                                message = "Błąd wyszukiwania: " + (e.message ?: "sieć niedostępna")
                            } finally {
                                searching = false
                            }
                        }
                    },
                ) { Text(if (searching) "Szukam..." else "Znajdź komputer w sieci") }
                if (discovered.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        discovered.forEach { candidate ->
                            FilterChip(
                                selected = remoteIp == candidate.ip,
                                onClick = { remoteIp = candidate.ip },
                                label = { Text(candidate.name + " · " + candidate.ip) },
                            )
                        }
                    }
                }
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
                    enabled = !busy && isPrivateLanAddress(remoteIp.trim()) && isLanSecret(secret),
                    onClick = {
                        scope.launch {
                            busy = true
                            message = "Łączenie z komputerem..."
                            try {
                                val data = repository.exportSyncSnapshot()
                                val replyText = withContext(Dispatchers.IO) {
                                    requestLanExchange(remoteIp.trim(), secret, encodeSyncSnapshot(data))
                                }
                                val reply = decodeSyncReply(replyText)
                                val imported = withContext(Dispatchers.IO) {
                                    repository.importMissingFromLan(reply.snapshot)
                                }
                                saveLastLanHostIp(remoteIp.trim())
                                message = "Wymiana książek zakończona. Przesyłanie okładek..."
                                val media = withContext(Dispatchers.IO) {
                                    synchronizeLanCovers(
                                        ip = remoteIp.trim(), secret = secret,
                                        originallyLocal = data.books,
                                        afterMerge = repository.books.value,
                                    )
                                }
                                val conflicts = (reply.serverConflicts + imported.conflictingTitles).distinct()
                                message = "Synchronizacja zakończona. " +
                                    "Windows: +" + reply.serverImportedBooks + " książek, " +
                                    reply.serverUpdatedBooks + " zaktualizowanych. " +
                                    "To urządzenie: +" + imported.importedBooks + " książek, " +
                                    imported.updatedBooks + " zaktualizowanych, " +
                                    imported.deletedBooks + " usuniętych. " +
                                    "Windows: " + reply.serverDeletedBooks + " usuniętych. " +
                                    "Okładki: wysłano " + media.uploaded + ", pobrano " +
                                    media.downloaded + ", nieudane " + media.failed + ". " +
                                    if (conflicts.isEmpty()) "Brak konfliktów."
                                    else "Konflikty (" + conflicts.size + "): " +
                                        conflicts.take(8).joinToString(", ") +
                                        ". Obie lokalne wersje pozostawiono bez zmian."
                            } catch (e: Exception) {
                                message = "Nie udało się połączyć: " +
                                    (e.message ?: "Sprawdź adres IP, kod i zaporę Windows")
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text(if (busy) "Synchronizowanie..." else "Synchronizuj książki i okładki") }
                if (message.isNotBlank()) {
                    Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
                if (conflicts.isNotEmpty()) {
                    LanConflictPanel(
                        repository = repository,
                        conflicts = conflicts,
                        disabled = busy,
                        onMessage = { message = it },
                    )
                }
                Text(
                    "Usunięcia książek są synchronizowane przez trwałe znaczniki. " +
                        "Konflikty można rozstrzygać poniżej, wybierając wersję lokalną " +
                        "albo zdalną. Po zachowaniu lokalnej wersji uruchom synchronizację " +
                        "ponownie, aby druga strona ją otrzymała. " +
                        "Zmiany nazw półek i trwałe parowanie pozostają w planie. " +
                        "Nie publikuj portów LAN w internecie.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Zamknij") } },
    )
}
