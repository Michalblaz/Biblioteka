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
fun LanSyncDialog(
    repository: LibraryRepository,
    onDismiss: () -> Unit,
    externalHost: LocalLanServer? = null,
    managedHost: Boolean = false,
) {
    val internallyCreated = remember(repository) { createLanServer(repository) }
    val host = externalHost ?: internallyCreated
    val scope = rememberCoroutineScope()
    var hosting by remember(managedHost) { mutableStateOf(managedHost) }
    var remoteIp by remember { mutableStateOf(loadLastLanHostIp()) }
    var qrIp by remember(host) { mutableStateOf(host?.addresses?.firstOrNull().orEmpty()) }
    var discovered by remember { mutableStateOf<List<DiscoveredLanHost>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var secret by remember { mutableStateOf("") }
    var trustedClients by remember { mutableStateOf(knownLanPeers(false)) }
    var trustedPhones by remember { mutableStateOf(knownLanPeers(true)) }
    var selectedPeerId by remember { mutableStateOf<String?>(null) }
    val chosenPeer = trustedClients.firstOrNull { it.id == selectedPeerId }
    var pairingBusy by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val conflicts by repository.syncConflicts.collectAsState()
    val scanQr = rememberLanQrScanner(
        onScanned = { content ->
            val parsed = parseLanPairingCode(content)
            if (parsed != null) {
                remoteIp = parsed.ip
                secret = parsed.secret
                selectedPeerId = null
                message = "Kod QR odczytany. Możesz uruchomić synchronizację lub trwale sparować urządzenia."
            } else {
                message = "Niepoprawny kod QR."
            }
        },
        onError = { message = it },
    )

    DisposableEffect(host, managedHost) {
        onDispose { if (!managedHost) host?.stop() }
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
                    if (managedHost) {
                        Text("Serwer działa automatycznie dzięki ustawieniom Windows.",
                            fontSize = 12.sp)
                    } else OutlinedButton(onClick = {
                        try {
                            if (hosting) {
                                host.stop()
                                hosting = false
                                message = "Udostępnianie zatrzymane."
                            } else {
                                host.start()
                                hosting = true
                                trustedPhones = knownLanPeers(true)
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
                            "Kod QR pozwala jednorazowo nadać telefonowi dostęp. " +
                                "Nie pokazuj go nieznajomym. " +
                                (if (managedHost) "Serwer działa do zamknięcia Biblioteki."
                                 else "Zamknięcie okna wyłącza serwer."),
                            fontSize = 11.sp,
                        )
                        Text("Sparowane telefony", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(onClick = { trustedPhones = knownLanPeers(true) }) {
                            Text("Odśwież listę telefonów")
                        }
                        if (trustedPhones.isEmpty()) {
                            Text("Brak zapisanych telefonów.", fontSize = 12.sp)
                        }
                        trustedPhones.forEach { phone ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(phone.name, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                TextButton(onClick = {
                                    forgetLanPeer(phone.id)
                                    trustedPhones = knownLanPeers(true)
                                    message = "Odebrano dostęp telefonowi: " + phone.name
                                }) { Text("Odbierz dostęp") }
                            }
                        }
                    }
                }

                Text(if (host == null) "Połącz telefon z komputerem" else "2. Połącz to urządzenie",
                    style = MaterialTheme.typography.titleSmall)
                if (trustedClients.isNotEmpty()) {
                    Text("Moje sparowane komputery",
                        style = MaterialTheme.typography.titleSmall)
                    trustedClients.forEach { peer ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = peer.id == selectedPeerId,
                                onClick = {
                                    selectedPeerId = peer.id
                                    remoteIp = peer.ip
                                    secret = ""
                                    message = "Wybrano zapisany komputer. Kod QR nie jest wymagany."
                                },
                                label = { Text(peer.name) },
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                forgetLanPeer(peer.id)
                                trustedClients = knownLanPeers(false)
                                if (selectedPeerId == peer.id) selectedPeerId = null
                                message = "Zapomniano komputer: " + peer.name
                            }) { Text("Zapomnij") }
                        }
                    }
                }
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
                                if (discovered.size == 1) {
                                    remoteIp = discovered.first().ip
                                    selectedPeerId = trustedClients.firstOrNull {
                                        it.hostId == discovered.first().hostId &&
                                            it.hostId.isNotBlank()
                                    }?.id
                                }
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
                                onClick = {
                                    remoteIp = candidate.ip
                                    selectedPeerId = trustedClients.firstOrNull {
                                        it.hostId == candidate.hostId && it.hostId.isNotBlank()
                                    }?.id
                                },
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
                if (chosenPeer == null) {
                    OutlinedTextField(
                        value = secret, onValueChange = { secret = it.trim() },
                        label = { Text("Kod QR / kod sesji (32 znaki)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        enabled = !busy && !pairingBusy &&
                            isPrivateLanAddress(remoteIp.trim()) && isLanSecret(secret),
                        onClick = {
                            scope.launch {
                                pairingBusy = true
                                try {
                                    val newPeer = withContext(Dispatchers.IO) {
                                        pairLanComputer(remoteIp.trim(), secret,
                                            localLanDeviceLabel())
                                    }
                                    trustedClients = knownLanPeers(false)
                                    selectedPeerId = newPeer.id
                                    secret = ""
                                    message = "Sparowano z " + newPeer.name +
                                        ". Następnym razem wybierz ten komputer bez QR."
                                } catch (e: Exception) {
                                    message = "Parowanie nie powiodło się: " +
                                        (e.message ?: "sprawdź kod QR i sieć")
                                } finally {
                                    pairingBusy = false
                                }
                            }
                        },
                    ) { Text(if (pairingBusy) "Parowanie..." else "Zaufaj temu komputerowi na stałe") }
                } else {
                    Text(
                        "Połączenie zaufane: " + chosenPeer.name +
                            ". Możesz synchronizować bez kodu QR.",
                        fontSize = 12.sp,
                    )
                    TextButton(onClick = {
                        selectedPeerId = null
                        secret = ""
                    }) { Text("Użyj jednorazowego kodu QR") }
                }
                Button(
                    enabled = !busy && !pairingBusy &&
                        isPrivateLanAddress(remoteIp.trim()) &&
                        (chosenPeer != null || isLanSecret(secret)),
                    onClick = {
                        scope.launch {
                            busy = true
                            message = "Łączenie z komputerem..."
                            try {
                                val data = repository.exportSyncSnapshot()
                                val key = chosenPeer?.secret ?: secret
                                val peerId = chosenPeer?.id
                                val replyText = withContext(Dispatchers.IO) {
                                    requestLanExchange(
                                        remoteIp.trim(), key, encodeSyncSnapshot(data), peerId
                                    )
                                }
                                val reply = decodeSyncReply(replyText)
                                val imported = withContext(Dispatchers.IO) {
                                    repository.importMissingFromLan(reply.snapshot)
                                }
                                saveLastLanHostIp(remoteIp.trim())
                                if (chosenPeer != null) {
                                    updateTrustedLanPeerIp(chosenPeer.id, remoteIp.trim())
                                    trustedClients = knownLanPeers(false)
                                }
                                message = "Wymiana książek zakończona. Przesyłanie okładek..."
                                val media = withContext(Dispatchers.IO) {
                                    synchronizeLanCovers(
                                        ip = remoteIp.trim(), secret = key,
                                        peerId = peerId,
                                        originallyLocal = data.books,
                                        afterMerge = repository.books.value,
                                    )
                                }
                                val conflicts = (reply.serverConflicts + imported.conflictingTitles).distinct()
                                val shelfConflicts = (reply.serverCollectionConflicts +
                                    imported.conflictingCollections).distinct()
                                message = "Synchronizacja zakończona. " +
                                    "Windows: +" + reply.serverImportedBooks + " książek, " +
                                    reply.serverUpdatedBooks + " zaktualizowanych. " +
                                    "To urządzenie: +" + imported.importedBooks + " książek, " +
                                    imported.updatedBooks + " zaktualizowanych, " +
                                    imported.deletedBooks + " usuniętych. " +
                                    "Windows: " + reply.serverDeletedBooks + " usuniętych. " +
                                    "Półki: " + imported.updatedCollections +
                                    " zaktualizowanych lokalnie, " +
                                    reply.serverUpdatedCollections + " na komputerze. " +
                                    (if (shelfConflicts.isEmpty()) "" else
                                        "Konflikty półek: " + shelfConflicts.joinToString(", ") + ". ") +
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
                        "Zmiany nazw półek pozostają w planie. " +
                        "Nie publikuj portów LAN w internecie.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Zamknij") } },
    )
}
