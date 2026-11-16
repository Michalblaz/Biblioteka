package org.example.project.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.ReadingStatus

/** Long-press actions; each operation targets the existing book and edition IDs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileBookQuickActions(
    book: LibraryBook,
    onDismiss: () -> Unit,
    onOpenBook: () -> Unit,
    onSetStatus: (ReadingStatus) -> Unit,
    onToggleWishlist: () -> Unit,
    onAddCopy: (String) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(book.title, style = MaterialTheme.typography.titleLarge)
            Text(
                "Szybkie akcje",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            ListItem(
                headlineContent = { Text("Czytam") },
                leadingContent = { Icon(Icons.Outlined.AutoStories, contentDescription = null) },
                trailingContent = {
                    if (book.tracking.readingStatus == ReadingStatus.READING)
                        Icon(Icons.Outlined.Check, contentDescription = null)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = { onSetStatus(ReadingStatus.READING); onDismiss() }) {
                Text("Ustaw jako: Czytam")
            }
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Przeczytana") },
                leadingContent = { Icon(Icons.Outlined.CheckCircleOutline, contentDescription = null) },
                trailingContent = {
                    if (book.tracking.readingStatus == ReadingStatus.FINISHED)
                        Icon(Icons.Outlined.Check, contentDescription = null)
                },
            )
            TextButton(onClick = { onSetStatus(ReadingStatus.FINISHED); onDismiss() }) {
                Text("Ustaw jako: Przeczytana")
            }
            HorizontalDivider()
            TextButton(
                onClick = { onToggleWishlist(); onDismiss() },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    if (book.tracking.isWishlisted) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(if (book.tracking.isWishlisted) "Usuń z życzeń" else "Dodaj do życzeń")
            }
            if (book.primaryEditionId != null) {
                TextButton(
                    onClick = { onAddCopy(book.primaryEditionId); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.AddCircleOutline, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Dodaj egzemplarz")
                }
            }
            FilledTonalButton(
                onClick = { onDismiss(); onOpenBook() },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Szczegóły i edycja")
            }
        }
    }
}
