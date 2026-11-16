package org.example.project.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.ReadingStatus

/** Light, predictable Material 3 bottom sheet after holding a book card. */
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(book.title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            QuickActionRow(
                label = "Czytam",
                icon = Icons.Outlined.AutoStories,
                selected = book.tracking.readingStatus == ReadingStatus.READING,
            ) { onSetStatus(ReadingStatus.READING); onDismiss() }
            QuickActionRow(
                label = "Przeczytana",
                icon = Icons.Outlined.CheckCircleOutline,
                selected = book.tracking.readingStatus == ReadingStatus.FINISHED,
            ) { onSetStatus(ReadingStatus.FINISHED); onDismiss() }
            QuickActionRow(
                label = "Nieprzeczytana",
                icon = Icons.Outlined.BookmarkBorder,
                selected = book.tracking.readingStatus == ReadingStatus.UNREAD,
            ) { onSetStatus(ReadingStatus.UNREAD); onDismiss() }
            HorizontalDivider()
            QuickActionRow(
                label = if (book.tracking.isWishlisted) "Usuń z życzeń" else "Dodaj do życzeń",
                icon = Icons.Outlined.FavoriteBorder,
            ) { onToggleWishlist(); onDismiss() }
            book.primaryEditionId?.let { editionId ->
                QuickActionRow(label = "Dodaj egzemplarz", icon = Icons.Outlined.AddCircleOutline) {
                    onAddCopy(editionId)
                    onDismiss()
                }
            }
            HorizontalDivider()
            QuickActionRow(label = "Szczegóły i edycja", icon = Icons.Outlined.Edit) {
                onDismiss()
                onOpenBook()
            }
        }
    }
}

@Composable
private fun QuickActionRow(
    label: String,
    icon: ImageVector,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = {
            if (selected) Icon(Icons.Outlined.Check, contentDescription = "Wybrano")
        },
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    )
}
