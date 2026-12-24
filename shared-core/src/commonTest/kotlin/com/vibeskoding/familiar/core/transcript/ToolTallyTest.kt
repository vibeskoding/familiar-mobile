package com.vibeskoding.familiar.core.transcript

import kotlin.test.Test
import kotlin.test.assertEquals

class ToolTallyTest {
    private fun call(name: String, path: String? = null) =
        ToolStep("id", name, listOfNotNull(path?.let { ToolField("file_path", it) }))

    @Test
    fun callsAreCountedByKindInTheOrderOfTheSummary() {
        val steps = listOf(call("Edit", "a"), call("Bash"), call("Bash"), call("mcp__x__y"), call("Read", "a"))
        val expected = listOf(
            ToolTally(ToolKind.Read, 1),
            ToolTally(ToolKind.Run, 2),
            ToolTally(ToolKind.Other, 1),
            ToolTally(ToolKind.Edit, 1),
        )
        assertEquals(expected, toolTally(steps))
        assertEquals(emptyList(), toolTally(emptyList()))
    }

    @Test
    fun aFileThatIsReadTwiceIsOneFileAndACallWithoutOneIsItsOwn() {
        val reads = listOf(call("Read", "a"), call("Read", "a"), call("Read", "b"), call("Read"), call("Read"))
        assertEquals(listOf(ToolTally(ToolKind.Read, 4)), toolTally(reads))
    }

    @Test
    fun aNameIsMatchedExactly() {
        assertEquals(ToolKind.Other, toolKindOf("bash"))
        assertEquals(ToolKind.Other, toolKindOf(""))
    }
}
