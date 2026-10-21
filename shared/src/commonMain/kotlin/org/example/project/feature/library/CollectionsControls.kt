package org.example.project.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.project.core.designsystem.LibraryColors
import org.example.project.core.model.BookCollection
import org.example.project.core.model.LibraryBook

@Composable
internal fun CollectionsManager(
    collections: List<BookCollection>,
    books: List<LibraryBook>,
    onAdd: (String, String) -> Unit,
    onUpdate: (String, String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }

    if (creating) {
        CollectionDialog(null, onDismiss = { creating = false }) { name, description ->
            onAdd(name, description)
            creating = false
        }
    }
    val edit = collections.firstOrNull { it.id == editing }
    if (edit != null) {
        CollectionDialog(edit, onDismiss = { editing = null }) { name, description ->
            onUpdate(edit.id, name, description)
            editing = null
        }
    }
    val remove = collections.firstOrNull { it.id == deleting }
    if (remove != null) {
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Usunąć półkę?") },
            text = {
                Text("Półka „" + remove.name + "” zostanie usunięta. Książki, ich wydania, okładki i wypożyczenia zostaną zachowane.")
            },
            confirmButton = {
                TextButton(onClick = { onDelete(remove.id); deleting = null }) { Text("Usuń półkę") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Anuluj") } },
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(LibraryColors.Panel).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Moje półki", color = LibraryColors.Paper, style = MaterialTheme.typography.titleMedium)
        Text(
            "Każda książka może należeć do kilku półek. Usunięcie półki nie usuwa książek.",
            color = LibraryColors.Muted, fontSize = 12.sp,
        )
        Button(onClick = { creating = true }) { Text("+ Nowa półka") }
        if (collections.isEmpty()) {
            Text("Brak własnych półek. Utwórz pierwszą i przypisz do niej książki.",
                color = LibraryColors.Muted, fontSize = 12.sp)
        }
        collections.forEach { collection ->
            val count = books.count { collection.id in it.collectionIds }
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
                    .background(LibraryColors.Elevated).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(collection.name + " · " + count + " książek",
                    color = LibraryColors.Paper, fontSize = 13.sp)
                if (collection.description.isNotBlank()) {
                    Text(collection.description, color = LibraryColors.Muted, fontSize = 12.sp)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = { editing = collection.id }) { Text("Edytuj") }
                    OutlinedButton(onClick = { deleting = collection.id }) { Text("Usuń") }
                }
            }
        }
    }
}

@Composable
internal fun BookCollectionsEditor(
    book: LibraryBook,
    collections: List<BookCollection>,
    onChange: (Set<String>) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(LibraryColors.Panel).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Własne półki", style = MaterialTheme.typography.titleMedium,
            color = LibraryColors.Paper)
        if (collections.isEmpty()) {
            Text("Nie masz jeszcze półek. Utwórz je w zakładce „Kolekcje”.",
                color = LibraryColors.Muted, fontSize = 12.sp)
        } else {
            Text("Wybierz półki, na których ma znajdować się ta książka.",
                color = LibraryColors.Muted, fontSize = 12.sp)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                collections.forEach { collection ->
                    val selected = collection.id in book.collectionIds
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onChange(
                                if (selected) book.collectionIds - collection.id
                                else book.collectionIds + collection.id
                            )
                        },
                        label = { Text(collection.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionDialog(
    initial: BookCollection?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nowa półka" else "Edytuj półkę") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Nazwa półki *") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Opis (opcjonalnie)") },
                    minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth(),
                )
                Text("Maksymalnie 100 znaków nazwy i 500 znaków opisu.",
                    color = LibraryColors.Muted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), description.trim()) },
                enabled = name.isNotBlank() && name.trim().length <= 100 &&
                    description.length <= 500,
            ) { Text("Zapisz") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}
