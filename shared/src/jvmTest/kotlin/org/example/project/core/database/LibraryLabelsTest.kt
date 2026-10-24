package org.example.project.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.model.BookFormData
import org.example.project.core.model.LibraryBook
import org.example.project.core.model.parseBookLabels
import org.example.project.core.sync.SyncSnapshot
import org.example.project.core.sync.encodeSyncSnapshot
import org.example.project.core.sync.decodeSyncSnapshot
import org.example.project.db.LibraryDatabase
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibraryLabelsTest {
    private fun open(file: File) = SqlDelightLibraryRepository(
        JdbcSqliteDriver("jdbc:sqlite:" + file.absolutePath, Properties(), LibraryDatabase.Schema)
    )

    @Test fun labelsSurviveUpdateReloadAndBackup() = runBlocking {
        val file = File.createTempFile("biblioteka-labels-", ".db")
        try {
            val repo = open(file)
            repo.saveBook(
                LibraryBook("book", "Książka", listOf("Autorka"),
                    genres = setOf("Fantasy"), tags = setOf("Na prezent"))
            )
            repo.updateBookWithPrimaryEdition(
                "book", BookFormData("Książka", "Autorka",
                    genres = setOf("Fantastyka", "Kryminał"),
                    tags = parseBookLabels("ulubione, Do kupienia"))
            )
            val book = repo.books.value.single()
            assertEquals(setOf("Fantastyka", "Kryminał"), book.genres)
            val snapshot = decodeSyncSnapshot(encodeSyncSnapshot(SyncSnapshot(listOf(book), emptyList())))
            assertEquals(book.tags, snapshot.books.single().tags)
            repo.close()
            val reopened = open(file)
            assertEquals(book.genres, reopened.books.value.single().genres)
            assertEquals(book.tags, reopened.books.value.single().tags)
            reopened.close()
        } finally {
            file.delete()
        }
    }

    @Test fun normalizationRemovesDuplicatesAndLimitsLabels() {
        val labels = parseBookLabels(" Fantasy, fantasy, Literatura , ,  Kryminał ")
        assertEquals(setOf("Fantasy", "Literatura", "Kryminał"), labels)
        assertTrue(parseBookLabels((0..70).joinToString(",")).size <= 16)
    }
}