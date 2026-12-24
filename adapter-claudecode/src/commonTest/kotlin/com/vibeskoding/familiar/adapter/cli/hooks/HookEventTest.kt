package com.vibeskoding.familiar.adapter.cli.hooks

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class HookEventTest {
    private val hash = "ab".repeat(32)
    private val use = ""","tool":"Bash","mode":"default","agent":"","input":"$hash""""

    private fun line(what: String, more: String, id: String = REQUEST_ID, version: String = "1") =
        """{"v":$version,"t":1,"id":"$id","what":"$what","event":"PermissionRequest","session":"$SESSION"$more}"""

    @Test
    fun readsEveryKindOfLine() {
        val asked = assertIs<HookEvent.Asked>(HookEvent.parse(line("request", """$use,"hash":"$hash","until":99""")))
        assertEquals(REQUEST_ID, asked.id)
        assertEquals(hash, asked.hash)
        assertEquals(99L, asked.until)
        assertEquals(ToolUse("Bash", hash), asked.use)
        assertIs<HookEvent.TooLarge>(HookEvent.parse(line("large", use)))
        HookEnd.entries.forEach { end ->
            val read = HookEvent.parse(line("end", ""","reason":"${end.key}""""))
            assertEquals(end, assertIs<HookEvent.Ended>(read).reason)
        }
    }

    @Test
    fun aStateWithoutAToolHasNone() {
        val read = HookEvent.parse(line("state", ""","tool":"","mode":"","input":""""", id = "-"))
        val state = assertIs<HookEvent.Happened>(read)
        assertEquals("PermissionRequest", state.event)
        assertNull(state.mode)
        assertNull(state.use)
    }

    @Test
    fun ignoresEveryOtherLine() {
        val wait = """$use,"hash":"$hash","until":99"""
        val lines = listOf(
            "",
            "{",
            "[]",
            "tail: file truncated",
            line("request", wait, version = "2"),
            line("request", wait, version = "\"1\""),
            line("request", wait, id = "../../../etc/passwd"),
            line("request", wait.replace("99", "\"99\"")),
            line("request", """$use,"hash":"x","until":99"""),
            line("request", ""","hash":"$hash","until":99"""),
            line("end", ""","reason":"because""""),
            line("other", ""),
            line("large", "").replace(SESSION, "me"),
            line("large", ""","x":"${"y".repeat(2_048)}""""),
        )
        lines.forEach { assertNull(HookEvent.parse(it), it) }
    }
}
