package org.example.project.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.project.core.designsystem.LibraryColors
import org.example.project.core.model.BookCollection
import org.example.project.core.model.CopyOwnership
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.ReadingStatus

data class LibraryNumbers(
    val uniqueTitles: Int,
    val ownedCopies: Int,
    val editions: Int,
    val finished: Int,
    val currentlyReading: Int,
    val activeLoans: Int,
    val wishes: Int,
    val authors: Int,
    val series: Int,
)

fun computeLibraryNumbers(books: List<LibraryBook>): LibraryNumbers = LibraryNumbers(
    uniqueTitles = books.size,
    ownedCopies = books.sumOf { book ->
        book.copies.count { it.ownership == CopyOwnership.OWNED }
    },
    editions = books.sumOf { it.editions.size },
    finished = books.count { it.tracking.readingStatus == ReadingStatus.FINISHED },
    currentlyReading = books.count { it.tracking.readingStatus == ReadingStatus.READING },
    activeLoans = books.sumOf { it.activeLoans.size },
    wishes = books.count { it.tracking.isWishlisted },
    authors = books.flatMap { it.authors }.map { it.lowercase().trim() }
        .filter { it.isNotBlank() }.distinct().size,
    series = books.mapNotNull { it.seriesName?.lowercase()?.trim() }
        .filter { it.isNotBlank() }.distinct().size,
)

@Composable
internal fun LibraryStatsView(
    books: List<LibraryBook>,
    modifier: Modifier = Modifier,
) {
    val stats = computeLibraryNumbers(books)
    val values = listOf(
        "Tytuły" to stats.uniqueTitles,
        "Egzemplarze" to stats.ownedCopies,
        "Wydania" to stats.editions,
        "Przeczytane" to stats.finished,
        "Aktualnie czytam" to stats.currentlyReading,
        "Wypożyczone" to stats.activeLoans,
        "Lista życzeń" to stats.wishes,
        "Autorzy" to stats.authors,
        "Serie" to stats.series,
    )
    val authors = books.flatMap { it.authors }
        .groupingBy { it.trim() }.eachCount()
        .toList().filter { it.first.isNotBlank() }
        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }
            .thenBy { it.first }).take(6)
    Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Twoja biblioteka w liczbach",
            style = MaterialTheme.typography.titleLarge, color = LibraryColors.Paper)
        values.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, number) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(LibraryColors.Panel).padding(12.dp),
                    ) {
                        Text(label, color = LibraryColors.Muted, fontSize = 11.sp)
                        Text(number.toString(), color = LibraryColors.Brass,
                            fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (authors.isNotEmpty()) {
            Text("Najczęściej występujący autorzy", color = LibraryColors.Paper,
                style = MaterialTheme.typography.titleMedium)
            val largest = authors.first().second.coerceAtLeast(1)
            authors.forEach { (name, count) ->
                Text(name + " • " + count + " książek", color = LibraryColors.Paper,
                    fontSize = 12.sp)
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    .background(LibraryColors.Panel)) {
                    Box(Modifier.fillMaxWidth(count.toFloat() / largest)
                        .fillMaxHeight().background(LibraryColors.Brass))
                }
            }
        }
        Text(
            "Statystyki są liczone na podstawie zapisanych książek i statusów. " +
                "Nie przypisujemy dat przeczytania, których aplikacja jeszcze nie przechowuje.",
            color = LibraryColors.Muted, fontSize = 11.sp,
        )
    }
}

@Composable
internal fun VirtualBookcaseView(
    books: List<LibraryBook>,
    collections: List<BookCollection>,
    onOpenBook: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups: List<Pair<String, List<LibraryBook>>> =
        collections.mapNotNull { c ->
            val inShelf = books.filter { c.id in it.collectionIds }
            if (inShelf.isEmpty()) null else c.name to inShelf
        } + listOfNotNull(
            books.filter { it.collectionIds.isEmpty() }
                .takeIf { it.isNotEmpty() }?.let { "Pozostałe książki" to it }
        )
    Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(17.dp),
    ) {
        Text("Wirtualny regał",
            style = MaterialTheme.typography.titleLarge, color = LibraryColors.Paper)
        Text("Książki na półkach — dotknij okładki, żeby otworzyć szczegóły.",
            color = LibraryColors.Muted, fontSize = 12.sp)
        if (groups.isEmpty()) {
            Text("Dodaj książki, aby zobaczyć je na regale.", color = LibraryColors.Muted)
        }
        groups.forEach { (name, sectionBooks) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium,
                    color = LibraryColors.Brass)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .background(LibraryColors.Panel.copy(alpha = 0.7f))
                        .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    sectionBooks.sortedWith(
                        compareBy<LibraryBook> { it.seriesName.orEmpty() }
                            .thenBy { it.seriesOrder ?: Int.MAX_VALUE }
                            .thenBy { it.title.lowercase() }
                    ).forEach { book ->
                        Column(
                            modifier = Modifier.width(98.dp).clickable {
                                onOpenBook(book.id)
                            },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val edition = book.primaryEdition
                            if (edition != null) {
                                // Uses the identical cached covers as the catalog grid.
                                BookCover(book.title, edition, Modifier.width(90.dp))
                            }
                            Text(
                                book.title, color = LibraryColors.Paper,
                                fontSize = 11.sp, maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(13.dp).clip(RoundedCornerShape(3.dp))
                        .background(Brush.verticalGradient(
                            listOf(LibraryColors.Brass.copy(alpha = 0.8f),
                                LibraryColors.Panel, LibraryColors.Ink)
                        ))
                )
            }
        }
    }
}
