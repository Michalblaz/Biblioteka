package org.example.project.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.project.core.model.LibraryBook
import org.example.project.core.designsystem.LibraryColors

@Composable
internal fun LibraryQualityPanel(
    books: List<LibraryBook>,
    onOpenBook: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val duplicates = remember(books) { findDuplicateSuggestions(books) }
    val incomplete = remember(books) { findIncompleteBooks(books) }
    var onlyDuplicates by remember { mutableStateOf(false) }
    LazyColumn(
        modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sprawdź bibliotekę", style = MaterialTheme.typography.headlineSmall,
                    color = LibraryColors.Paper)
                Text(
                    "Możliwe duplikaty: " + duplicates.size + " grup • brakujące informacje: " +
                        incomplete.size + " książek",
                    color = LibraryColors.Brass, fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !onlyDuplicates,
                        onClick = { onlyDuplicates = false }, label = { Text("Brakujące dane") })
                    FilterChip(selected = onlyDuplicates,
                        onClick = { onlyDuplicates = true }, label = { Text("Duplikaty") })
                }
            }
        }
        if (onlyDuplicates) {
            if (duplicates.isEmpty()) {
                item { Text("Nie znaleziono potencjalnych duplikatów.", color = LibraryColors.Muted) }
            }
            items(duplicates, key = { group ->
                "dupe:" + group.books.map { it.id }.sorted().joinToString("|") + group.reason
            }) { group ->
                Column(
                    Modifier.fillMaxWidth().background(LibraryColors.Panel, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(group.reason, color = LibraryColors.Brass, fontSize = 13.sp)
                    group.books.forEach { book ->
                        Text(
                            book.title + " • " + book.authors.joinToString(", "),
                            modifier = Modifier.fillMaxWidth().clickable { onOpenBook(book.id) }
                                .padding(vertical = 5.dp),
                            color = LibraryColors.Paper,
                        )
                    }
                }
            }
            item {
                Text("Propozycje wymagają sprawdzenia. Nic nie jest automatycznie łączone ani usuwane.",
                    color = LibraryColors.Muted, fontSize = 11.sp)
            }
        } else {
            if (incomplete.isEmpty()) {
                item { Text("Wszystkie podstawowe informacje są uzupełnione.",
                    color = LibraryColors.Muted) }
            }
            items(incomplete, key = { "missing:" + it.book.id }) { issue ->
                Column(
                    Modifier.fillMaxWidth().background(LibraryColors.Panel, RoundedCornerShape(12.dp))
                        .clickable { onOpenBook(issue.book.id) }.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(issue.book.title, color = LibraryColors.Paper)
                    Text("Do uzupełnienia: " + issue.missing.joinToString(", "),
                        color = LibraryColors.Muted, fontSize = 12.sp)
                }
            }
        }
    }
}
