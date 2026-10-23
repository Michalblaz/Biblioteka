package org.example.project.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.project.core.catalog.SeriesCatalogSuggestion
import org.example.project.core.catalog.discoverRelatedSeriesBooks
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.project.core.designsystem.LibraryColors
import org.example.project.core.model.LibraryBook

@Composable
internal fun SeriesProgressPanel(
    books: List<LibraryBook>,
    chosenSeries: String?,
    seriesTotals: Map<String, Int>,
    onSetTotal: (String, Int?) -> Unit,
) {
    val series = calculateSeriesProgress(books, seriesTotals)
    if (series.isEmpty()) return
    val selected = chosenSeries?.let { selected ->
        series.firstOrNull { seriesKey(it.name) == seriesKey(selected) }
    }
    val scope = rememberCoroutineScope()
    var suggestions by remember(selected?.name) {
        mutableStateOf<List<SeriesCatalogSuggestion>>(emptyList())
    }
    var lookupBusy by remember(selected?.name) { mutableStateOf(false) }
    var lookupDone by remember(selected?.name) { mutableStateOf(false) }
    val allGaps = series.sumOf { it.possibleMissingCount }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (selected == null) {
            val unnumbered = series.sumOf { it.withoutNumber }
            Text(
                series.size.toString() + " serii • " + allGaps +
                    " możliwych brakujących tomów",
                style = MaterialTheme.typography.titleSmall, color = LibraryColors.Brass,
            )
            if (unnumbered > 0) {
                Text("Książki bez numeru tomu: $unnumbered. Wybierz serię, aby sprawdzić braki.",
                    fontSize = 11.sp, color = LibraryColors.Muted)
            }
        } else {
            val highest = selected.highestKnownVolume
            Text(
                selected.name + " • posiadane: " + selected.ownedCount +
                    (selected.expectedTotal?.let { " z $it" } ?: ""),
                style = MaterialTheme.typography.titleSmall, color = LibraryColors.Brass,
            )
            if (selected.missingVolumes.isNotEmpty()) {
                val missing = selected.missingVolumes.take(18).joinToString(", ")
                Text(
                    "Brakujące numery: " + missing +
                        if (selected.missingVolumes.size > 18) " i kolejne" else "",
                    color = LibraryColors.Paper, fontSize = 12.sp,
                )
                if (selected.wishlistedVolumes.isNotEmpty()) {
                    Text(
                        "Na liście życzeń: tom " +
                            selected.wishlistedVolumes.joinToString(", "),
                        color = LibraryColors.Muted, fontSize = 11.sp,
                    )
                }
            } else if (highest != null) {
                Text(
                    if (selected.totalVerified) "Wszystkie tomy w ustawionym zakresie są posiadane."
                    else "Nie ma luk do tomu $highest. Dalsze tomy mogą istnieć.",
                    color = LibraryColors.Paper, fontSize = 12.sp,
                )
            } else {
                Text("Brak numeracji tomów. Uzupełnij numery w szczegółach książek.",
                    color = LibraryColors.Muted, fontSize = 12.sp)
            }
            if (selected.withoutNumber > 0) {
                Text("Bez numeru tomu: " + selected.withoutNumber,
                    color = LibraryColors.Muted, fontSize = 11.sp)
            }
            var totalDraft by remember(selected.name, selected.expectedTotal) {
                mutableStateOf(selected.expectedTotal?.toString().orEmpty())
            }
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(
                    value = totalDraft,
                    onValueChange = { totalDraft = it.filter(Char::isDigit).take(3) },
                    modifier = Modifier.width(140.dp),
                    singleLine = true,
                    label = { Text("Liczba tomów") },
                )
                OutlinedButton(
                    enabled = totalDraft.toIntOrNull()?.let { it in 1..999 } == true,
                    onClick = { onSetTotal(selected.name, totalDraft.toIntOrNull()) },
                ) { Text("Zapisz") }
                if (selected.expectedTotal != null) {
                    TextButton(onClick = {
                        onSetTotal(selected.name, null)
                        totalDraft = ""
                    }) { Text("Usuń") }
                }
            }
            OutlinedButton(
                enabled = !lookupBusy,
                onClick = {
                    scope.launch {
                        lookupBusy = true
                        lookupDone = false
                        val matching = books.filter {
                            seriesKey(it.seriesName.orEmpty()) == seriesKey(selected.name)
                        }
                        suggestions = withContext(Dispatchers.IO) {
                            runCatching {
                                discoverRelatedSeriesBooks(
                                    selected.name,
                                    matching.flatMap { it.authors }.distinct(),
                                    matching.map { it.title }.toSet(),
                                )
                            }.getOrDefault(emptyList())
                        }
                        lookupBusy = false
                        lookupDone = true
                    }
                },
            ) { Text(if (lookupBusy) "Szukam..." else "Szukaj innych tytułów w katalogach") }
            if (lookupDone) {
                if (suggestions.isEmpty()) {
                    Text("Brak pewnych propozycji w dostępnych katalogach.",
                        color = LibraryColors.Muted, fontSize = 11.sp)
                } else {
                    Text("Propozycje z katalogów — zweryfikuj przynależność do serii.",
                        color = LibraryColors.Muted, fontSize = 11.sp)
                    suggestions.take(9).forEach { item ->
                        Text(
                            item.title + " • " + item.source +
                                (item.isbn?.let { " • ISBN $it" } ?: "") +
                                (if (item.explicitlyInSeries) " • katalog: seria" else " • niepotwierdzone"),
                            color = LibraryColors.Paper, fontSize = 11.sp,
                        )
                    }
                }
            }
            Text(
                if (selected.expectedTotal == null)
                    "Nieznana długość serii — pokazujemy luki tylko w znanej numeracji."
                else if (!selected.totalVerified)
                    "Wpisana liczba tomów jest mniejsza od numeru w katalogu. Sprawdź ją."
                else
                    "Liczba tomów została ustawiona ręcznie; nie jest potwierdzona przez katalogi.",
                color = LibraryColors.Muted, fontSize = 11.sp,
            )
        }
    }
}
