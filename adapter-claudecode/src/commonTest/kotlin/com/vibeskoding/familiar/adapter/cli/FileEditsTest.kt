package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.render.DiffHunk
import com.vibeskoding.familiar.core.render.TextEdit
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.ToolStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val HUNK = """{"oldStart":3,"newStart":4,"lines":[" a","-b","+c"]}"""

class FileEditsTest {
    private fun viewOf(line: String) = conversationView(listOf(TranscriptLine.Whole(0L, line)))

    private fun stepOf(name: String, input: String): ToolStep {
        val call = """{"type":"tool_use","id":"t","name":"$name","input":$input}"""
        val view = viewOf("""{"type":"assistant","message":{"content":[$call]}}""")
        return assertIs<ConversationEntry.Said>(view.entries.single()).steps.single()
    }

    private fun patchesOf(result: String, ids: List<String> = listOf("t")): List<List<DiffHunk>> {
        val blocks = ids.joinToString(",") { """{"type":"tool_result","tool_use_id":"$it","content":"ok"}""" }
        val line = """{"type":"user","message":{"content":[$blocks]},"toolUseResult":$result}"""
        return viewOf(line).results.values.map { it.patch }
    }

    @Test
    fun anEditSaysWhatItReplacesAndKeepsItsFields() {
        val step = stepOf("Edit", """{"file_path":"/a","old_string":"x","new_string":"","replace_all":true}""")
        assertEquals(listOf(TextEdit("x", "")), step.edits)
        assertEquals(setOf("old_string", "new_string"), step.editFields)
        assertEquals(4, step.input.size)
    }

    @Test
    fun aNewFileIsNumberedFromItsFirstLine() {
        val step = stepOf("Write", """{"file_path":"/a","content":"x\ny"}""")
        assertEquals(listOf(TextEdit("", "x\ny", start = 1)), step.edits)
        assertEquals(setOf("content"), step.editFields)
        assertEquals(listOf(TextEdit("", "z")), stepOf("NotebookEdit", """{"new_source":"z"}""").edits)
    }

    @Test
    fun aListOfEditsIsReplacedOnlyWhenTheChangeSaysAllOfIt() {
        val edit = """{"old_string":"a","new_string":"b"}"""
        assertEquals(setOf("edits"), stepOf("MultiEdit", """{"edits":[$edit,$edit]}""").editFields)
        val withMore = stepOf("MultiEdit", """{"edits":[{"old_string":"a","new_string":"b","replace_all":true}]}""")
        assertEquals(1, withMore.edits.size)
        assertEquals(emptySet(), withMore.editFields)
        val broken = stepOf("MultiEdit", """{"edits":[$edit,7,{"old_string":"a"}]}""")
        assertEquals(1, broken.edits.size)
        assertEquals(emptySet(), broken.editFields)
    }

    @Test
    fun anotherToolOrShapeAsksForNoEdit() {
        val inputs = listOf(
            "Bash" to """{"old_string":"a","new_string":"b"}""",
            "Edit" to """{"old_string":"a","new_string":7}""",
            "Edit" to """"raw"""",
            "MultiEdit" to """{"edits":"a"}""",
            "Write" to """{"content":["a"]}""",
        )
        for ((name, input) in inputs) assertEquals(emptyList(), stepOf(name, input).edits, "$name $input")
    }

    @Test
    fun aResultBringsThePatchOfItsFile() {
        assertEquals(
            listOf(listOf(DiffHunk(3, 4, listOf(" a", "-b", "+c")))),
            patchesOf("""{"structuredPatch":[$HUNK]}"""),
        )
    }

    @Test
    fun aPatchThatCannotBeToldOrReadIsLeftOut() {
        assertEquals(listOf(emptyList(), emptyList()), patchesOf("""{"structuredPatch":[$HUNK]}""", listOf("a", "b")))
        val broken = listOf(
            """"Error"""",
            "null",
            """{"structuredPatch":{}}""",
            """{"structuredPatch":[7,{"lines":"a"},{"lines":[]}]}""",
            """{"structuredPatch":[{"oldStart":1,"newStart":1,"lines":["+a",7]}]}""",
        )
        for (result in broken) assertEquals(listOf(emptyList()), patchesOf(result), result)
        val unplaced = """{"structuredPatch":[{"oldStart":"3","newStart":-1,"lines":["+a"]}]}"""
        assertEquals(listOf(listOf(DiffHunk(null, null, listOf("+a")))), patchesOf(unplaced))
    }
}
