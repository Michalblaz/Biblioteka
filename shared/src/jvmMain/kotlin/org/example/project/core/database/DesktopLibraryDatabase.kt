package org.example.project.core.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import org.example.project.db.LibraryDatabase
import java.io.File
import java.util.Properties
import java.util.UUID

fun createDesktopLibraryRepository(): LibraryRepository {
    val appData = System.getenv("LOCALAPPDATA")
    val dir = if (appData.isNullOrBlank()) File(System.getProperty("user.home"), ".biblioteka")
              else File(appData, "Biblioteka")
    require(dir.isDirectory || dir.mkdirs()) { "Nie można utworzyć katalogu: " + dir }
    val dbFile = File(dir, "biblioteka.db")
    val driver = JdbcSqliteDriver(
        "jdbc:sqlite:" + dbFile.absolutePath,
        Properties(),
        LibraryDatabase.Schema,
    )
    return SqlDelightLibraryRepository(driver)
}

actual fun newRecordId(): String = UUID.randomUUID().toString()
actual fun currentTimeMillis(): Long = System.currentTimeMillis()
