package org.example.project.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.project.core.designsystem.LibraryColors
import org.example.project.core.model.BookBinding
import org.example.project.core.model.BookEdition
import org.example.project.core.model.CoverStyle
import org.example.project.core.model.LibraryBook

/**
 * M1.2: wspólny, adaptacyjny interfejs na Android i Windows.
 * Na tym etapie nie ma jeszcze logowania, edycji, ani trwałego zapisu.
 */
@Composable
fun LibraryScreen(
    books: List<LibraryBook>,
    openBookId: String?,
    onOpenBook: (String) -> Unit,
    onBack: () -> Unit,
    onMakeCoverPrimary: (String, String) -> Unit,
    onCreateBook: (String, String) -> Unit,
    onAddEdition: (String, String, BookBinding) -> Unit,
    onAddCopy: (String, String) -> Unit,
    onDeleteBook: (String) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(LibraryColors.Ink)) {
        val desktop = maxWidth >= 780.dp
        Row(Modifier.fillMaxSize()) {
            if (desktop) {
                LibrarySidebar()
            }
            val currentBook = books.firstOrNull { it.id == openBookId }
            if (currentBook != null) {
                BookDetails(
                    book = currentBook,
                    desktop = desktop,
                    onBack = onBack,
                    onMakePrimary = { onMakeCoverPrimary(currentBook.id, it) },
                    onAddEdition = { publisher, binding -> onAddEdition(currentBook.id, publisher, binding) },
                    onAddCopy = { editionId -> onAddCopy(currentBook.id, editionId) },
                    onDelete = { onDeleteBook(currentBook.id) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                LibraryOverview(
                    books = books,
                    desktop = desktop,
                    onOpenBook = onOpenBook,
                    onCreateBook = onCreateBook,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LibrarySidebar() {
    Column(
        Modifier
            .fillMaxHeight()
            .width(222.dp)
            .background(Color(0xFF101617))
            .padding(22.dp),
    ) {
        Text("▥ Biblioteka", style = MaterialTheme.typography.titleLarge, color = LibraryColors.Brass)
        Spacer(Modifier.height(36.dp))
        Text(
            "▦   Moja biblioteka",
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(LibraryColors.Elevated).padding(13.dp),
            color = LibraryColors.Paper,
        )
        Spacer(Modifier.height(18.dp))
        Text("Serie", color = LibraryColors.Muted)
        Spacer(Modifier.height(14.dp))
        Text("Lista życzeń", color = LibraryColors.Muted)
        Spacer(Modifier.height(14.dp))
        Text("Wypożyczenia", color = LibraryColors.Muted)
        Spacer(Modifier.weight(1f))
        Text("M1 • wersja demonstracyjna", color = LibraryColors.Muted, fontSize = 11.sp)
    }
}

@Composable
private fun LibraryOverview(
    books: List<LibraryBook>,
    desktop: Boolean,
    onOpenBook: (String) -> Unit,
    onCreateBook: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    val visible = books.filter { book ->
        val q = search.trim()
        q.isEmpty() ||
            book.title.contains(q, ignoreCase = true) ||
            book.authors.any { it.contains(q, ignoreCase = true) } ||
            book.editions.any { it.isbn13?.contains(q) == true }
    }

    Column(modifier.fillMaxSize().padding(if (desktop) 28.dp else 16.dp)) {
        Text(
            "Moja biblioteka",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = LibraryColors.Paper,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Twoja prywatna kolekcja • wersja demonstracyjna",
            color = LibraryColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = { showAddDialog = true }, modifier = Modifier.align(Alignment.End)) {
            Text("+ Dodaj książkę")
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LibraryStatistic("Książki", books.size.toString(), Modifier.weight(1f))
            LibraryStatistic("Egzemplarze", books.sumOf { it.ownedCopyCount }.toString(), Modifier.weight(1f))
            if (desktop) {
                LibraryStatistic("Wydania", books.sumOf { it.editions.size }.toString(), Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Szukaj po tytule, autorze lub ISBN") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            "Katalog (" + visible.size + ")",
            style = MaterialTheme.typography.titleMedium,
            color = LibraryColors.Paper,
        )
        Spacer(Modifier.height(10.dp))
        if (visible.isEmpty()) {
            Text(
                if (books.isEmpty()) "Twoja biblioteka jest pusta. Dodaj pierwszą książkę." else "Nie znaleziono książek pasujących do wyszukiwania.",
                color = LibraryColors.Muted,
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (desktop) 176.dp else 148.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 22.dp),
            ) {
                items(visible, key = { it.id }) { book ->
                    LibraryBookCard(book = book, onClick = { onOpenBook(book.id) })
                }
            }
        }
        if (showAddDialog) {
            NewBookDialog(
                onDismiss = { showAddDialog = false },
                onSave = { title, author ->
                    showAddDialog = false
                    onCreateBook(title, author)
                },
            )
        }
    }
}

@Composable
private fun LibraryStatistic(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(13.dp))
            .background(LibraryColors.Panel).padding(15.dp),
    ) {
        Text(label, color = LibraryColors.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = LibraryColors.Brass, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LibraryBookCard(book: LibraryBook, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(LibraryColors.Panel).clickable(onClick = onClick).padding(11.dp),
    ) {
        val cover = book.primaryEdition
        if (cover != null) {
            BookCover(
                title = book.title,
                edition = cover,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            book.title,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = LibraryColors.Paper,
            fontSize = 13.sp,
        )
        Text(
            book.authors.joinToString(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = LibraryColors.Muted,
            fontSize = 11.sp,
        )
        Spacer(Modifier.height(5.dp))
        Text(
            book.editions.size.toString() + " wyd. • " + book.ownedCopyCount + " egz.",
            color = LibraryColors.Brass,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun BookDetails(
    book: LibraryBook,
    desktop: Boolean,
    onBack: () -> Unit,
    onMakePrimary: (String) -> Unit,
    onAddEdition: (String, BookBinding) -> Unit,
    onAddCopy: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var previewEditionId by remember(book.id) {
        mutableStateOf(book.primaryEdition?.id)
    }
    val preview = book.editions.firstOrNull { it.id == previewEditionId } ?: book.primaryEdition
    var showEditionDialog by remember(book.id) { mutableStateOf(false) }
    var showDeleteDialog by remember(book.id) { mutableStateOf(false) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(if (desktop) 28.dp else 16.dp),
    ) {
        OutlinedButton(onClick = onBack) { Text("← Wróć do biblioteki") }
        Spacer(Modifier.height(20.dp))
        Text(
            book.title,
            style = MaterialTheme.typography.headlineMedium,
            color = LibraryColors.Paper,
            fontWeight = FontWeight.SemiBold,
        )
        Text(book.authors.joinToString(), color = LibraryColors.Muted)
        Spacer(Modifier.height(18.dp))

        if (desktop) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                if (preview != null) {
                    BookCover(book.title, preview, Modifier.width(168.dp))
                }
                BookInformation(book, preview, Modifier.weight(1f))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (preview != null) {
                    BookCover(book.title, preview, Modifier.width(110.dp))
                }
                BookInformation(book, preview, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(26.dp))
        Text(
            "Wydania i okładki (" + book.editions.size + ")",
            style = MaterialTheme.typography.titleLarge,
            color = LibraryColors.Paper,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Wybierz wydanie, aby obejrzeć jego okładkę. Możesz ustawić dowolne jako główne.",
            color = LibraryColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = { showEditionDialog = true }) { Text("+ Dodaj wydanie") }
        Spacer(Modifier.height(14.dp))

        book.editions.forEach { edition ->
            val primary = book.primaryEdition?.id == edition.id
            val chosen = preview?.id == edition.id
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (chosen) LibraryColors.Elevated else LibraryColors.Panel)
                    .clickable { previewEditionId = edition.id }
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BookCover(book.title, edition, Modifier.width(70.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        edition.publisher ?: "Nieznane wydawnictwo",
                        color = LibraryColors.Paper,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                    )
                    Text(
                        bindingLabel(edition.binding) + " • " +
                            (edition.publicationYear?.toString() ?: "rok nieznany"),
                        color = LibraryColors.Muted,
                        fontSize = 11.sp,
                    )
                    Text(
                        "ISBN: " + (edition.isbn13 ?: "brak") +
                            " • egzemplarze: " + book.copiesForEdition(edition.id),
                        color = LibraryColors.Muted,
                        fontSize = 11.sp,
                    )
                    if (primary) {
                        Text("★ Główna okładka", color = LibraryColors.Brass, fontSize = 12.sp)
                    } else {
                        OutlinedButton(
                            onClick = {
                                previewEditionId = edition.id
                                onMakePrimary(edition.id)
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        ) {
                            Text("Ustaw jako główną", fontSize = 11.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = { onAddCopy(edition.id) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    ) {
                        Text("+ Dodaj egzemplarz", fontSize = 11.sp)
                    }
                }
            }
        }
        Text(
            "Pokazane okładki są ilustracjami zastępczymi. Obsługa zdjęć okładek i trwały zapis pojawią się w kolejnym module.",
            color = LibraryColors.Muted,
            fontSize = 11.sp,
        )
        Spacer(Modifier.height(18.dp))
        OutlinedButton(onClick = { showDeleteDialog = true }) {
            Text("Usuń książkę")
        }
        Spacer(Modifier.height(24.dp))

        if (showEditionDialog) {
            NewEditionDialog(
                onDismiss = { showEditionDialog = false },
                onSave = { publisher, binding ->
                    showEditionDialog = false
                    onAddEdition(publisher, binding)
                },
            )
        }
        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Usunąć książkę?") },
                text = { Text("Spowoduje to też usunięcie wszystkich wydań i egzemplarzy tej książki z lokalnej bazy.") },
                confirmButton = {
                    Button(onClick = {
                        showDeleteDialog = false
                        onDelete()
                        onBack()
                    }) { Text("Usuń") }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showDeleteDialog = false }) { Text("Anuluj") }
                },
            )
        }
    }
}

@Composable
private fun BookInformation(book: LibraryBook, preview: BookEdition?, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(book.description, color = LibraryColors.Paper, fontSize = 13.sp)
        Text("Posiadane egzemplarze: " + book.ownedCopyCount, color = LibraryColors.Brass)
        Text("Liczba wydań: " + book.editions.size, color = LibraryColors.Muted, fontSize = 12.sp)
        if (book.seriesName != null) {
            Text("Seria: " + book.seriesName, color = LibraryColors.Muted, fontSize = 12.sp)
        }
        if (preview != null) {
            Text(
                "Oglądane wydanie: " + (preview.publicationYear?.toString() ?: "bez roku"),
                color = LibraryColors.Muted,
                fontSize = 12.sp,
            )
        }
    }
}

private fun bindingLabel(binding: BookBinding): String = when (binding) {
    BookBinding.HARD -> "Twarda oprawa"
    BookBinding.SOFT -> "Miękka oprawa"
    BookBinding.EBOOK -> "E-book"
    BookBinding.UNKNOWN -> "Nieznana oprawa"
}

@Composable
private fun BookCover(
    title: String,
    edition: BookEdition,
    modifier: Modifier = Modifier,
) {
    val colors = when (edition.placeholderStyle) {
        CoverStyle.NAVY -> listOf(Color(0xFF425B6A), Color(0xFF142731))
        CoverStyle.PLUM -> listOf(Color(0xFF744D67), Color(0xFF2D253C))
        CoverStyle.MOSS -> listOf(Color(0xFF637E68), Color(0xFF21352D))
        CoverStyle.AMBER -> listOf(Color(0xFF937449), Color(0xFF392C25))
    }
    Box(
        modifier = modifier.aspectRatio(0.73f)
            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 9.dp, bottomEnd = 9.dp, bottomStart = 3.dp))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("✦", color = LibraryColors.Brass, fontSize = 24.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                title.uppercase(),
                color = LibraryColors.Paper,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text("◆", color = LibraryColors.Brass, fontSize = 12.sp)
        }
    }
}


@Composable
private fun NewBookDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nowa książka") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text("Tytuł") },
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    singleLine = true,
                    label = { Text("Autor") },
                )
                Text(
                    "Powstanie pierwsze wydanie z jednym egzemplarzem. Możesz potem dodać kolejne wydania.",
                    fontSize = 12.sp,
                    color = LibraryColors.Muted,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && author.isNotBlank(),
                onClick = { onSave(title.trim(), author.trim()) },
            ) { Text("Zapisz") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}

@Composable
private fun NewEditionDialog(
    onDismiss: () -> Unit,
    onSave: (String, BookBinding) -> Unit,
) {
    var publisher by remember { mutableStateOf("") }
    var binding by remember { mutableStateOf(BookBinding.HARD) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nowe wydanie") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = publisher,
                    onValueChange = { publisher = it },
                    singleLine = true,
                    label = { Text("Wydawnictwo (opcjonalnie)") },
                )
                Text("Rodzaj oprawy", color = LibraryColors.Paper)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(BookBinding.HARD, BookBinding.SOFT).forEach { option ->
                        OutlinedButton(onClick = { binding = option }) {
                            Text(
                                (if (binding == option) "✓ " else "") + bindingLabel(option),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
                Text(
                    "Nowe wydanie nie ma jeszcze egzemplarzy. Dodasz je w szczegółach.",
                    fontSize = 12.sp,
                    color = LibraryColors.Muted,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(publisher, binding) }) { Text("Dodaj") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Anuluj") }
        },
    )
}
