package org.example.project.core.settings

import org.example.project.core.designsystem.LibraryVisualTheme
import org.example.project.core.designsystem.paletteFor
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LibraryAppearanceTest {
    @Test
    fun userChoicesSurviveSerialization() {
        val original = LibraryAppearance(
            theme = LibraryVisualTheme.NEON,
            backgroundRef = "cover:123e4567-e89b-12d3-a456-426614174000",
            emblemRef = "cover:123e4567-e89b-12d3-a456-426614174001",
            backgroundDim = 63,
            useEmblemOnMissingCovers = true,
            libraryName = "Pod Fioletowym Motylem",
            showOpeningAnimation = false,
        )
        assertEquals(original, decodeAppearance(encodeAppearance(original)))
        assertEquals(LibraryAppearance(), decodeAppearance(encodeAppearance(LibraryAppearance())))
    }

    @Test
    fun nameAndSplashSettingsRemainBackwardCompatible() {
        val legacy = """{"version":1,"theme":"INK","dim":74,"background":null,"emblem":null}"""
        val restored = decodeAppearance(legacy)
        assertEquals("", restored.libraryName)
        assertEquals(true, restored.showOpeningAnimation)

        val named = restored.copy(libraryName = "Fioletowy Motyl", showOpeningAnimation = false)
        assertEquals(named, decodeAppearance(encodeAppearance(named)))
        assertEquals("", decodeAppearance(encodeAppearance(named.copy(libraryName = "   "))).libraryName)
        assertEquals(64, decodeAppearance(encodeAppearance(named.copy(libraryName = "a".repeat(90)))).libraryName.length)
    }

    @Test
    fun seriesLengthIsOptionalAndLocallyRemembered() {
        val chosen = LibraryAppearance(seriesTotals = mapOf("akademia cienia" to 7))
        assertEquals(7, decodeAppearance(encodeAppearance(chosen))
            .seriesTotals["akademia cienia"])
        val legacy = """{"version":1,"theme":"INK","background":null,"emblem":null}"""
        assertEquals(emptyMap(), decodeAppearance(legacy).seriesTotals)
    }

    @Test
    fun fullscreenIsTheDefaultAndModeSurvivesReload() {
        assertEquals(DesktopWindowMode.FULLSCREEN, LibraryAppearance().desktopWindowMode)
        assertEquals(
            DesktopWindowMode.WINDOWED,
            decodeAppearance(
                encodeAppearance(LibraryAppearance(desktopWindowMode = DesktopWindowMode.WINDOWED))
            ).desktopWindowMode,
        )
        val legacy = """{"version":1,"theme":"INK","background":null,"emblem":null}"""
        assertEquals(DesktopWindowMode.FULLSCREEN, decodeAppearance(legacy).desktopWindowMode)
    }

    @Test
    fun automaticHostingIsOptInAndSurvivesRestart() {
        val initial = LibraryAppearance()
        assertEquals(false, initial.autoLanHost)
        val selected = initial.copy(autoLanHost = true)
        val restored = decodeAppearance(encodeAppearance(selected))
        assertEquals(true, restored.autoLanHost)
        assertEquals(false, decodeAppearance(encodeAppearance(initial)).autoLanHost)
    }

    @Test
    fun audioPreferencesAreOptionalAndPersisted() {
        val original = LibraryAppearance(
            openingMusic = false, ambientMusic = false, musicVolume = 0,
        )
        assertEquals(original, decodeAppearance(encodeAppearance(original)))
        val legacy = """{"version":1,"theme":"INK","background":null,"emblem":null}"""
        val fromLegacy = decodeAppearance(legacy)
        assertTrue(fromLegacy.openingMusic)
        assertTrue(fromLegacy.ambientMusic)
        assertEquals(18, fromLegacy.musicVolume)
        val unusual = decodeAppearance(
            encodeAppearance(LibraryAppearance(musicVolume = 200))
        )
        assertEquals(100, unusual.musicVolume)
    }

    @Test
    fun invalidImageIdentifiersCannotAccessArbitraryPaths() {
        val malicious = """{"version":1,"theme":"INK","background":"cover:../../secret",
            "emblem":null,"dim":70,"missingCovers":false}"""
        assertFailsWith<IllegalArgumentException> { decodeAppearance(malicious) }
        assertNull(decodeAppearance(encodeAppearance(LibraryAppearance())).backgroundRef)
    }

    @Test
    fun unfamiliarThemeSafelyFallsBackAndBrightnessIsClamped() {
        val unknown = """{"version":1,"theme":"NO_LONGER_EXISTS","dim":120,
            "background":null,"emblem":null,"missingCovers":false}"""
        val decoded = decodeAppearance(unknown)
        assertEquals(LibraryVisualTheme.INK, decoded.theme)
        assertEquals(95, decoded.backgroundDim)
    }

    @Test
    fun eachThemeHasReadablePaletteAndDistinctAccent() {
        val palettes = LibraryVisualTheme.entries.map(::paletteFor)
        assertEquals(8, palettes.size)
        assertEquals(8, palettes.map { it.accent }.distinct().size)
        assertTrue(palettes.all { it.ink != it.paper && it.ink != it.accent })
        assertTrue(palettes.all { it.panel != it.elevated && it.muted != it.ink })
    }
}
