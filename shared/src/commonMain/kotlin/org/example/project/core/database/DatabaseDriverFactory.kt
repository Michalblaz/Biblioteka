package org.example.project.core.database

import app.cash.sqldelight.db.SqlDriver

interface DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

/** One local database per installation; cloud synchronization is a later stage. */
fun createBookRepository(factory: DatabaseDriverFactory): BookRepository {
    val driver = factory.createDriver()
    driver.execute(null, "PRAGMA foreign_keys = ON", 0)
    return SqlDelightBookRepository(LibraryDatabase(driver))
}
