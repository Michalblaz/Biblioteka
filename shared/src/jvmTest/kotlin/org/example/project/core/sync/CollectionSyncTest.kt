package org.example.project.core.sync

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.example.project.core.database.SqlDelightLibraryRepository
import org.example.project.db.LibraryDatabase
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CollectionSyncTest {
    private fun db(f: File)=SqlDelightLibraryRepository(
        JdbcSqliteDriver("jdbc:sqlite:" + f.absolutePath, Properties(), LibraryDatabase.Schema)
    )
    @Test
    fun shelfMetadataPropagatesInBothDirectionsWhenOnlyOneSideEdits()=runBlocking {
        val fa=File.createTempFile("shelf-host-", ".db")
        val fb=File.createTempFile("shelf-guest-", ".db")
        try {
            val a=db(fa);val b=db(fb)
            a.addCollection("Fantasy","Stara półka")
            b.importMissingFromLan(a.exportSyncSnapshot())
            a.importMissingFromLan(b.exportSyncSnapshot())
            val id=a.collections.value.single().id
            a.updateCollection(id,"Fantasy PL","Nowy opis")
            val first=b.importMissingFromLan(a.exportSyncSnapshot())
            assertEquals(1,first.updatedCollections)
            assertEquals("Fantasy PL",b.collections.value.single().name)
            assertEquals("Nowy opis",b.collections.value.single().description)
            a.importMissingFromLan(b.exportSyncSnapshot())
            b.updateCollection(id,"Ulubione fantasy","Opis z telefonu")
            val back=a.importMissingFromLan(b.exportSyncSnapshot())
            assertEquals(1,back.updatedCollections)
            assertEquals("Ulubione fantasy",a.collections.value.single().name)
            a.close();b.close()
        } finally {fa.delete();fb.delete()}
    }
    @Test
    fun independentEditsKeepBothCopiesAndReportConflict()=runBlocking {
        val fa=File.createTempFile("shelf-conflict-a-", ".db")
        val fb=File.createTempFile("shelf-conflict-b-", ".db")
        try {
            val a=db(fa);val b=db(fb)
            a.addCollection("Fantasy","")
            b.importMissingFromLan(a.exportSyncSnapshot())
            a.importMissingFromLan(b.exportSyncSnapshot())
            val id=a.collections.value.single().id
            a.updateCollection(id,"Na półce A","Pierwsza")
            b.updateCollection(id,"Na półce B","Druga")
            val report=a.importMissingFromLan(b.exportSyncSnapshot())
            assertTrue(report.conflictingCollections.isNotEmpty())
            assertEquals("Na półce A",a.collections.value.single().name)
            a.close();b.close()
        } finally {fa.delete();fb.delete()}
    }
}
