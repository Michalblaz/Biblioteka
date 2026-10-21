package org.example.project

import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import org.example.project.core.database.DesktopDatabaseDriverFactory
import org.example.project.core.database.createBookRepository

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Biblioteka",
    ) {
        val repository = remember {
            createBookRepository(DesktopDatabaseDriverFactory())
        }
        App(repository)
    }
}
