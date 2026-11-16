package org.example.project.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import org.example.project.core.model.BookCopy
import org.example.project.core.model.BookLoan
import org.example.project.core.model.CopyOwnership
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.formatLoanDate
import org.example.project.core.database.currentTimeMillis

/** Both Windows and Android use the same loan-management panel. */
@Composable
fun LoanPanel(
    book: LibraryBook,
    onLend: (copyId: String, borrower: String, days: Int?, note: String) -> Unit,
    onReturn: (loanId: String) -> Unit,
) {
    var lendingCopyId by remember(book.id) { mutableStateOf<String?>(null) }
    var returningLoanId by remember(book.id) { mutableStateOf<String?>(null) }
    val now = currentTimeMillis()

    val pendingCopy = book.copies.firstOrNull { it.id == lendingCopyId }
    if (pendingCopy != null) {
        LendDialog(
            onDismiss = { lendingCopyId = null },
            onSave = { borrower, days, note ->
                onLend(pendingCopy.id, borrower, days, note)
                lendingCopyId = null
            },
        )
    }

    val returning = book.loans.firstOrNull { it.id == returningLoanId && it.active }
    if (returning != null) {
        AlertDialog(
            onDismissRequest = { returningLoanId = null },
            title = { Text("Potwierdź zwrot") },
            text = { Text("Zakończyć wypożyczenie dla: " + returning.borrower + "? Zapis pozostanie w historii.") },
            confirmButton = {
                TextButton(onClick = {
                    onReturn(returning.id)
                    returningLoanId = null
                }) { Text("Zwrócono") }
            },
            dismissButton = { TextButton(onClick = { returningLoanId = null }) { Text("Anuluj") } },
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(LibraryColors.Panel).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Wypożyczenia", color = LibraryColors.Paper,
            style = MaterialTheme.typography.titleLarge)
        val active = book.activeLoans
        val borrowed = book.copies.filter { it.ownership == CopyOwnership.BORROWED }
        Text(
            "Wypożyczone komuś: " + active.size +
                "  •  od innych: " + borrowed.size,
            color = LibraryColors.Brass, fontSize = 12.sp,
        )

        if (active.isEmpty() && borrowed.isEmpty()) {
            Text("Brak aktywnych wypożyczeń.", color = LibraryColors.Muted,
                fontSize = 12.sp)
        }
        if (borrowed.isNotEmpty()) {
            Text("Pożyczone od innych", style = MaterialTheme.typography.titleMedium,
                color = LibraryColors.Paper)
            borrowed.forEach { copy ->
                val edition = book.editions.firstOrNull { it.id == copy.editionId }
                val who = copy.location?.removePrefix("Od: ")?.takeIf(String::isNotBlank)
                Text(
                    (who?.let { "Od: $it" } ?: "Osoba nieznana") +
                        (edition?.publisher?.let { " · $it" } ?: ""),
                    color = LibraryColors.Brass, fontSize = 12.sp,
                )
            }
        }
        active.forEach { loan ->
            LoanRow(loan, now) {
                OutlinedButton(onClick = { returningLoanId = loan.id }) {
                    Text("Oznacz zwrot", fontSize = 12.sp)
                }
            }
        }

        val freeCopies = book.copies.filter { copy ->
            copy.ownership == CopyOwnership.OWNED && !copy.lentOut &&
                active.none { it.copyId == copy.id }
        }
        if (freeCopies.isNotEmpty()) {
            Text("Dostępne egzemplarze", style = MaterialTheme.typography.titleMedium,
                color = LibraryColors.Paper)
            freeCopies.forEachIndexed { index, copy ->
                val edition = book.editions.firstOrNull { it.id == copy.editionId }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Egzemplarz " + (index + 1) + " · " +
                            (edition?.publisher ?: "wydanie bez wydawnictwa"),
                            color = LibraryColors.Paper, fontSize = 12.sp)
                        if (!copy.location.isNullOrBlank()) {
                            Text("Miejsce: " + copy.location, color = LibraryColors.Muted,
                                fontSize = 11.sp)
                        }
                    }
                    OutlinedButton(onClick = { lendingCopyId = copy.id }) {
                        Text("Wypożycz", fontSize = 12.sp)
                    }
                }
            }
        }

        if (book.loans.any { !it.active }) {
            Text("Historia zwrotów", style = MaterialTheme.typography.titleMedium,
                color = LibraryColors.Paper)
            book.loans.filter { !it.active }.forEach { loan ->
                LoanRow(loan, now)
            }
        }
    }
}

@Composable
private fun LoanRow(loan: BookLoan, now: Long, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
            .background(LibraryColors.Elevated).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(loan.borrower, color = LibraryColors.Paper,
            style = MaterialTheme.typography.titleSmall)
        Text("Wypożyczono: " + (if (loan.lentAtMillis <= 0L) "data nieznana" else formatLoanDate(loan.lentAtMillis)),
            color = LibraryColors.Muted, fontSize = 12.sp)
        if (loan.dueAtMillis != null) {
            Text(
                "Planowany zwrot: " + formatLoanDate(loan.dueAtMillis) +
                    (if (loan.overdue(now)) " · po terminie" else ""),
                color = if (loan.overdue(now)) MaterialTheme.colorScheme.error else LibraryColors.Muted,
                fontSize = 12.sp,
            )
        }
        if (!loan.active) {
            Text("Zwrócono: " + formatLoanDate(loan.returnedAtMillis!!),
                color = LibraryColors.Brass, fontSize = 12.sp)
        }
        if (loan.note.isNotBlank()) {
            Text(loan.note, color = LibraryColors.Muted, fontSize = 12.sp)
        }
        action?.invoke()
    }
}

@Composable
internal fun LendDialog(
    onDismiss: () -> Unit,
    onSave: (String, Int?, String) -> Unit,
) {
    var borrower by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("14") }
    var note by remember { mutableStateOf("") }
    val due = if (days.isBlank()) null else days.toIntOrNull()
    val valid = borrower.trim().isNotBlank() && borrower.length <= 120 &&
        note.length <= 1000 && (days.isBlank() || due != null && due in 1..3650)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wypożycz egzemplarz") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 390.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = borrower, onValueChange = { borrower = it },
                    label = { Text("Komu wypożyczono *") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                )
                OutlinedTextField(
                    value = days, onValueChange = { days = it },
                    label = { Text("Zwrot za ile dni? (puste = bez terminu)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    isError = !days.isBlank() && (due == null || due !in 1..3650),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 14, 30).forEach { preset ->
                        OutlinedButton(onClick = { days = preset.toString() }) {
                            Text("$preset dni")
                        }
                    }
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Notatka (opcjonalnie)") },
                    modifier = Modifier.fillMaxWidth(), maxLines = 3,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(borrower.trim(), due, note.trim()) },
                enabled = valid) { Text("Zapisz wypożyczenie") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}
