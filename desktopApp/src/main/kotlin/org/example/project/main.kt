package org.example.project

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import org.example.project.core.database.createDesktopLibraryRepository

fun main() {
    val repository = createDesktopLibraryRepository()
    try {
        application {
            Window(onCloseRequest = ::exitApplication, title = "Biblioteka") {
                App(repository)
            }
        }
    } finally {
        repository.close()
    }
}