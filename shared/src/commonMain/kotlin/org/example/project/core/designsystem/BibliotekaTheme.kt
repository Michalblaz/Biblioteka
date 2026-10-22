package org.example.project.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/** Eight coherent high-contrast dark palettes for the entire multiplatform UI. */
enum class LibraryVisualTheme(val displayName: String) {
    INK("Atrament i mosiądz"),
    AMETHYST("Ametystowy"),
    NEON("Neonowy cyber"),
    EMERALD("Szmaragdowy"),
    MIDNIGHT("Nocny granat"),
    CRIMSON("Karmazynowy"),
    FOREST("Leśna magia"),
    FROST("Lodowy błękit"),
}

data class LibraryPalette(
    val ink: Color,
    val panel: Color,
    val elevated: Color,
    val accent: Color,
    val paper: Color,
    val muted: Color,
    val outline: Color,
    val success: Color,
)

fun paletteFor(theme: LibraryVisualTheme): LibraryPalette = when (theme) {
    LibraryVisualTheme.INK -> LibraryPalette(
        Color(0xFF151A1C), Color(0xFF22292B), Color(0xFF2B3537),
        Color(0xFFC3A173), Color(0xFFF0E7D8), Color(0xFFABB3AF),
        Color(0xFF425052), Color(0xFF79B39A),
    )
    LibraryVisualTheme.AMETHYST -> LibraryPalette(
        Color(0xFF171022), Color(0xFF251A36), Color(0xFF37284B),
        Color(0xFFC49BFF), Color(0xFFF3EAFE), Color(0xFFBFACD4),
        Color(0xFF59446A), Color(0xFF98D4C8),
    )
    LibraryVisualTheme.NEON -> LibraryPalette(
        Color(0xFF080D16), Color(0xFF121D2B), Color(0xFF1C2A3B),
        Color(0xFF28F0D0), Color(0xFFE3FAFF), Color(0xFF9EBCD2),
        Color(0xFF37546A), Color(0xFFE17CFF),
    )
    LibraryVisualTheme.EMERALD -> LibraryPalette(
        Color(0xFF101D1A), Color(0xFF1B302A), Color(0xFF274239),
        Color(0xFF9FE1B5), Color(0xFFF0F9F1), Color(0xFFAEC8BC),
        Color(0xFF49665B), Color(0xFFDBD99C),
    )
    LibraryVisualTheme.MIDNIGHT -> LibraryPalette(
        Color(0xFF0D1425), Color(0xFF1A263B), Color(0xFF26364F),
        Color(0xFF9EBFF8), Color(0xFFF1F4FF), Color(0xFFAFBED7),
        Color(0xFF415471), Color(0xFF8CCED7),
    )
    LibraryVisualTheme.CRIMSON -> LibraryPalette(
        Color(0xFF211116), Color(0xFF341E28), Color(0xFF452A37),
        Color(0xFFFFA4B7), Color(0xFFFFF0F1), Color(0xFFD7B1BA),
        Color(0xFF744454), Color(0xFFE7BC85),
    )
    LibraryVisualTheme.FOREST -> LibraryPalette(
        Color(0xFF121D15), Color(0xFF213025), Color(0xFF2E4433),
        Color(0xFFD1D99B), Color(0xFFF3F4E8), Color(0xFFBFC4AC),
        Color(0xFF56644B), Color(0xFFA8C5A6),
    )
    LibraryVisualTheme.FROST -> LibraryPalette(
        Color(0xFF10212A), Color(0xFF1C333F), Color(0xFF294655),
        Color(0xFFACECF6), Color(0xFFE6F8FF), Color(0xFFAFC9D6),
        Color(0xFF4C6A78), Color(0xFFAFDAE5),
    )
}

private val LocalLibraryPalette = compositionLocalOf { paletteFor(LibraryVisualTheme.INK) }

/**
 * Existing UI components use LibraryColors: retaining these names means every
 * screen immediately follows the chosen scheme with no per-screen duplication.
 */
object LibraryColors {
    val Ink: Color @Composable get() = LocalLibraryPalette.current.ink
    val Panel: Color @Composable get() = LocalLibraryPalette.current.panel
    val Elevated: Color @Composable get() = LocalLibraryPalette.current.elevated
    val Brass: Color @Composable get() = LocalLibraryPalette.current.accent
    val Paper: Color @Composable get() = LocalLibraryPalette.current.paper
    val Muted: Color @Composable get() = LocalLibraryPalette.current.muted
    val Outline: Color @Composable get() = LocalLibraryPalette.current.outline
    val Success: Color @Composable get() = LocalLibraryPalette.current.success
}

@Composable
fun BibliotekaTheme(
    visualTheme: LibraryVisualTheme = LibraryVisualTheme.INK,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(visualTheme)
    CompositionLocalProvider(LocalLibraryPalette provides palette) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.ink,
                secondary = palette.success,
                onSecondary = palette.ink,
                background = palette.ink,
                onBackground = palette.paper,
                surface = palette.panel,
                onSurface = palette.paper,
                surfaceVariant = palette.elevated,
                onSurfaceVariant = palette.muted,
                outline = palette.outline,
            ),
            content = content,
        )
    }
}
