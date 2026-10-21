package org.example.project.core.database

import android.content.Context
import org.example.project.core.media.AndroidLibraryMediaContext
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import org.example.project.db.LibraryDatabase
import java.util.UUID

fun createAndroidLibraryRepository(context: Context): LibraryRepository {
    AndroidLibraryMediaContext.app = context.applicationContext
    return SqlDelightLibraryRepository(
        AndroidSqliteDriver(LibraryDatabase.Schema, context.applicationContext, "biblioteka.db")
    )
}

actual fun newRecordId(): String = UUID.randomUUID().toString()
actual fun currentTimeMillis(): Long = System.currentTimeMillis()
