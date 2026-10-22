package org.example.project.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object LibraryColors {
    val Ink = Color(0xFF151A1C)
    val Panel = Color(0xFF22292B)
    val Elevated = Color(0xFF2B3537)
    val Brass = Color(0xFFC3A173)
    val Paper = Color(0xFFF0E7D8)
    val Muted = Color(0xFFABB3AF)
    val Outline = Color(0xFF425052)
    val Success = Color(0xFF79B39A)
}

private val inkAndBrassColors = darkColorScheme(
    primary = LibraryColors.Brass,
    onPrimary = LibraryColors.Ink,
    background = LibraryColors.Ink,
    onBackground = LibraryColors.Paper,
    surface = LibraryColors.Panel,
    onSurface = LibraryColors.Paper,
    surfaceVariant = LibraryColors.Elevated,
    onSurfaceVariant = LibraryColors.Muted,
    outline = LibraryColors.Outline,
    secondary = LibraryColors.Success,
)

@Composable
fun BibliotekaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = inkAndBrassColors, content = content)
}
