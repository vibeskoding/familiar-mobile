package com.vibeskoding.familiar.core.design

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemesTest {
    private fun assertContrast(theme: String, name: String, foreground: Argb, background: Argb, minimum: Double) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(ratio >= minimum, "$theme $name: ${ratio.toString().take(PRINTED)}:1 is below $minimum:1")
    }

    @Test
    fun textColoursReachFourPointFiveToOneOnTheirSurfaces() {
        for ((theme, palette) in themesUnderTest) {
            val s = palette.surface
            for (background in listOf(s.background, s.surface, s.surfaceVariant)) {
                assertContrast(theme, "foreground", s.foreground, background, TEXT_MINIMUM)
                assertContrast(theme, "foregroundMuted", s.foregroundMuted, background, TEXT_MINIMUM)
            }
            assertContrast(theme, "foreground on sidebar", s.foreground, s.sidebar, TEXT_MINIMUM)
            assertContrast(theme, "foregroundMuted on sidebar", s.foregroundMuted, s.sidebar, TEXT_MINIMUM)
            val a = palette.accent
            for (background in listOf(s.background, s.surface)) {
                assertContrast(theme, "accent text", a.accent, background, TEXT_MINIMUM)
                assertContrast(theme, "danger text", a.danger, background, TEXT_MINIMUM)
                assertContrast(theme, "warning text", a.warning, background, TEXT_MINIMUM)
                assertContrast(theme, "success text", a.success, background, TEXT_MINIMUM)
                assertContrast(theme, "waiting text", palette.state.waitingText, background, TEXT_MINIMUM)
                assertContrast(theme, "working text", palette.state.workingText, background, TEXT_MINIMUM)
            }
            assertContrast(theme, "onAccent on accent", a.onAccent, a.accent, TEXT_MINIMUM)
        }
    }

    @Test
    fun codeColoursReachFourPointFiveToOneOnTheCodeBackground() {
        for ((theme, palette) in themesUnderTest) {
            val code = palette.code
            val named = code.syntax.zip(
                listOf(
                    "keyword", "control", "string", "number", "comment", "function",
                    "type", "variable", "tag", "attribute", "punctuation",
                ),
            )
            assertEquals(named.size, code.syntax.size)
            for ((colour, name) in named) assertContrast(theme, "code $name", colour, code.background, TEXT_MINIMUM)
        }
    }

    @Test
    fun stateAndFocusIndicatorsReachThreeToOneOnTheBackground() {
        for ((theme, palette) in themesUnderTest) {
            val background = palette.surface.background
            val state = palette.state
            val indicators = mapOf(
                "focus" to palette.accent.focus, "idle" to state.idle, "waiting" to state.waiting,
                "working" to state.working,
                "done" to state.done, "stopped" to state.stopped, "archived" to state.archived,
                "brand" to state.brand, "accent" to palette.accent.accent,
            )
            for ((name, colour) in indicators) assertContrast(theme, name, colour, background, NON_TEXT_MINIMUM)
        }
    }

    @Test
    fun stateIndicatorsOnSurfaceStayAboveThreeToOneExceptTheBrandMark() {
        for ((theme, palette) in themesUnderTest) {
            val surface = palette.surface.surface
            val state = palette.state
            val indicators = mapOf(
                "focus" to palette.accent.focus,
                "waiting" to state.waiting,
                "working" to state.working,
                "done" to state.done,
                "stopped" to state.stopped,
                "idle" to state.idle,
                "archived" to state.archived,
            )
            for ((name, colour) in indicators) {
                assertContrast(theme, "$name on surface", colour, surface, NON_TEXT_MINIMUM)
            }
        }
    }

    @Test
    fun theStatusColoursAreThoseOfTheSharedStatusMatrix() {
        val expected = mapOf(
            Themes.light to listOf("#6a45d9", "#b85a00", "#8a6d00", "#1e7a32", "#c62828", "#6b6b6b"),
            Themes.dark to listOf("#8b6cf0", "#f27b21", "#ebc000", "#40a34d", "#e24c4b", "#8e8e8e"),
        )
        expected.forEach { (palette, colours) ->
            val shown = with(palette.state) { listOf(idle, working, waiting, done, stopped, archived) }
            assertEquals(colours, shown.map { it.toHex() })
            assertEquals(setOf(palette.state.idle), with(palette.state) { setOf(panel, saved, interrupted) })
            assertEquals(palette.state.archived, palette.state.rewound)
        }
    }

    @Test
    fun aTerminalHasSixteenColoursAndReadableText() {
        for ((theme, palette) in themesUnderTest) {
            val terminal = palette.terminal
            assertEquals(ANSI_COLOURS, terminal.ansi.size)
            assertContrast(theme, "terminal text", terminal.foreground, terminal.background, TEXT_MINIMUM)
            assertContrast(theme, "terminal cursor", terminal.cursor, terminal.background, NON_TEXT_MINIMUM)
        }
        assertEquals("#cd3131", Themes.light.terminal.ansi[1].toHex())
        assertEquals("#a5a5a5", Themes.light.terminal.ansi.last().toHex())
        assertEquals("#0dbc79", Themes.dark.terminal.ansi[2].toHex())
    }

    @Test
    fun noThemeColourIsTheForbiddenTerracotta() {
        val forbidden = Argb.rgb(FORBIDDEN_TERRACOTTA)
        for ((theme, palette) in themesUnderTest) {
            for ((name, colour) in palette.namedColours()) {
                assertTrue(
                    colour.value != forbidden.value,
                    "$theme $name uses the forbidden colour ${forbidden.toHex()}",
                )
            }
        }
    }

    @Test
    fun aCodeBlockHasAnEdgeEvenWhereItsBackgroundEqualsThePageBackground() {
        for ((theme, palette) in themesUnderTest) {
            assertTrue(palette.code.border != palette.code.background, "$theme code border")
            assertTrue(
                palette.code.border.value == palette.surface.border.value,
                "$theme code border is the border token",
            )
        }
        assertEquals(Themes.light.surface.background.value, Themes.light.code.background.value)
    }

    @Test
    fun lightCodeBackgroundIsTheVsCodeLightPlusEditorWhite() {
        assertEquals("#ffffff", Themes.light.code.background.toHex())
        assertEquals("#1e1e1e", Themes.dark.code.background.toHex())
    }

    @Test
    fun surfaceAndStateColoursMatchThePrototypeTokens() {
        assertEquals("#ffffff", Themes.light.surface.background.toHex())
        assertEquals("#1f1f1f", Themes.dark.surface.background.toHex())
        assertEquals("#005fb8", Themes.light.accent.accent.toHex())
        assertEquals("#4daafc", Themes.dark.accent.accent.toHex())
        assertEquals("#ff9a1f", Themes.dark.state.brand.toHex())
        assertEquals("#e86a00", Themes.light.state.brand.toHex())
        assertEquals("#00000066", Themes.light.surface.scrim.toHex())
        assertEquals("#00000099", Themes.dark.surface.scrim.toHex())
    }

    @Test
    fun codeAndDiffColoursMatchVsCodeLightPlusAndDarkPlus() {
        assertEquals("#0000ff", Themes.light.code.keyword.toHex())
        assertEquals("#569cd6", Themes.dark.code.keyword.toHex())
        assertEquals("#9bb9551a", Themes.light.code.diffAdd.toHex())
        assertEquals("#ff000033", Themes.dark.code.diffRemoveWord.toHex())
    }

    private companion object {
        const val TEXT_MINIMUM = 4.5
        const val ANSI_COLOURS = 16
        const val NON_TEXT_MINIMUM = 3.0
        const val FORBIDDEN_TERRACOTTA = 0xD97757L
        const val PRINTED = 5
    }
}
