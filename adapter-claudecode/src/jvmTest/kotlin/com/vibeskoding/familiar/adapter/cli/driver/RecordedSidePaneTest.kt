package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.terminal.ScreenEmulator
import com.vibeskoding.familiar.core.terminal.TerminalScreen
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val RECORDING = "/driver/diffpane-2.1.357.json"

/**
 * The bytes of the CLI 2.1.357 with the pane of a changed file open and a permission dialog beside it, recorded for
 * familiar-vscode (its `test/fixtures`, MIT). The file in the pane draws a dialog of its own.
 */
class RecordedSidePaneTest {
    private val screens: Map<String, TerminalScreen> by lazy {
        val text = assertNotNull(javaClass.getResource(RECORDING)).readText()
        assertNotNull(Json.parseToJsonElement(text).jsonObject["screens"]).jsonObject.mapValues { (_, it) -> draw(it) }
    }

    private fun draw(recorded: JsonElement): TerminalScreen {
        fun field(name: String) = assertNotNull(recorded.jsonObject[name]).jsonPrimitive
        val emulator = ScreenEmulator(field("cols").int, field("rows").int)
        emulator.feed(field("output").content.encodeToByteArray())
        return emulator.screen()
    }

    @Test
    fun nothingOfTheFileIsLeft() {
        assertEquals(setOf("110x40", "200x50", "500x60"), screens.keys)
        screens.forEach { (size, screen) ->
            val lines = screen.withoutSidePane().rows.map { it.text }
            assertTrue(screen.rows.any { "rm -rf" in it.text }, "$size: the file is on the screen")
            assertTrue(lines.none { "│" in it || "rm -rf" in it }, size)
            assertEquals(1, lines.count { it.trim() == "❯ 1. Yes" }, size)
        }
    }

    @Test
    fun theDialogIsNotTheMessageBox() {
        screens.forEach { (size, screen) -> assertNull(promptScreenOf(screen), size) }
    }
}
