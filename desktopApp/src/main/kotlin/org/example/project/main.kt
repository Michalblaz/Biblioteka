package org.example.project

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.example.project.core.database.createDesktopLibraryRepository
import org.example.project.core.settings.DesktopWindowMode
import org.example.project.core.settings.loadLibraryAppearance

fun main() {
    val repository = createDesktopLibraryRepository()
    try {
        application {
            val initialMode = loadLibraryAppearance().desktopWindowMode
            val windowState = rememberWindowState(
                placement = initialMode.toPlacement(),
                size = DpSize(1100.dp, 740.dp),
            )
            Window(
                onCloseRequest = ::exitApplication,
                title = "Biblioteka",
                state = windowState,
                icon = painterResource("biblioteka_icon.png"),
                onPreviewKeyEvent = { event ->
                    if (event.type != KeyEventType.KeyDown) {
                        false
                    } else when (event.key) {
                        Key.F11 -> {
                            windowState.placement = if (windowState.placement == WindowPlacement.Fullscreen) {
                                WindowPlacement.Floating
                            } else {
                                WindowPlacement.Fullscreen
                            }
                            true
                        }
                        Key.Escape -> {
                            if (windowState.placement == WindowPlacement.Fullscreen) {
                                windowState.placement = WindowPlacement.Floating
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                },
            ) {
                App(
                    repository,
                    onDesktopWindowModeChanged = { mode ->
                        windowState.placement = mode.toPlacement()
                    },
                )
            }
        }
    } finally {
        repository.close()
    }
}

private fun DesktopWindowMode.toPlacement(): WindowPlacement = when (this) {
    DesktopWindowMode.FULLSCREEN -> WindowPlacement.Fullscreen
    DesktopWindowMode.WINDOWED -> WindowPlacement.Floating
}
