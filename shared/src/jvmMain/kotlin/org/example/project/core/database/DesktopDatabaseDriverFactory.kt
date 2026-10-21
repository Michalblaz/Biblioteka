package org.example.project.core.database

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.Properties

class DesktopDatabaseDriverFactory : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver {
        val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
        val directory = if (appData != null) {
            File(appData, "Biblioteka")
        } else {
            File(System.getProperty("user.home"), ".biblioteka")
        }
        check(directory.isDirectory || directory.mkdirs()) {
            "Nie udało się utworzyć katalogu bazy danych: " + directory.absolutePath
        }
        val file = File(directory, "biblioteka.db")
        return JdbcSqliteDriver(
            "jdbc:sqlite:" + file.absolutePath,
            Properties(),
            LibraryDatabase.Schema,
        )
    }
}
