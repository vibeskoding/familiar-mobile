package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.DecisionKind
import com.vibeskoding.familiar.core.approval.InputField
import com.vibeskoding.familiar.core.approval.RequestContent
import com.vibeskoding.familiar.core.approval.TextEdit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RequestReaderTest {
    @Test
    fun keepsTheWholeInput() {
        val command = """echo \"a\"\n\u202e日本"""
        val input = """{"command":"$command","description":"Say a","dangerouslyDisableSandbox":true,"n":[1, 2]}"""
        val read = request(requestText(input = input, extra = ""","agent_id":"a1","agent_type":"reviewer""""))
        assertEquals(input, read.input)
        assertEquals(RequestContent.Tool("""echo "a"""" + "\n\u202E日本"), read.content)
        assertEquals(
            listOf("command", "description", "dangerouslyDisableSandbox", "n"),
            read.fields.map(InputField::name),
        )
        assertEquals("true", read.fields[2].value)
        assertEquals("reviewer", read.origin.agent)
        assertEquals("/srv/app", read.origin.folder)
        assertEquals(DecisionKind.Approval, read.decision.kind)
        assertEquals("Bash", read.decision.title)
    }

    @Test
    fun refusesWhatTwoReadersCouldReadDifferently() {
        val twice = listOf(
            requestText(input = """{"command":"ls","command":"rm -rf ~"}"""),
            requestText(input = """{"command":"ls","\u0063ommand":"rm -rf ~"}"""),
            requestText(input = """{"a":[{"b":1,"b":2}]}"""),
            requestText(extra = ""","tool_name":"Read""""),
            requestText(extra = ""","\u0074ool_name":"Read""""),
        )
        twice.forEach { assertNull(read(it), it) }
        assertNotNull(read(requestText(input = """{"command":"ls","x":{"command":"ls"},"y":[{"a":1},{"a":1}]}""")))
    }

    @Test
    fun refusesWhatIsNoRequest() {
        val broken = listOf(
            "",
            "null",
            "[]",
            "{}",
            requestText().dropLast(1),
            requestText().replace(SESSION, "../../etc"),
            requestText(tool = ""),
            requestText(input = "[]"),
            requestText(input = "\"ls\""),
            requestText() + "x",
        )
        broken.forEach { assertNull(read(it), it) }
        assertNull(read(requestText().replace("npm", "n\u00FFm").encodeToByteArray().map(::brokenByte).toByteArray()))
    }

    /** Turns the first byte of a two-byte letter into one that no UTF-8 text has. */
    private fun brokenByte(byte: Byte): Byte = if (byte == 0xC3.toByte()) 0xFF.toByte() else byte

    @Test
    fun theLargestRequestIsReadAndOneByteMoreIsNot() {
        val frame = requestText(input = """{"command":""}""").length
        fun sized(bytes: Int) = requestText(input = """{"command":"${"a".repeat(bytes - frame)}"}""")
        assertNotNull(read(sized(RequestReader.MAX_REQUEST_BYTES)))
        assertNull(read(sized(RequestReader.MAX_REQUEST_BYTES + 1)))
    }

    @Test
    fun showsEditsAndNewFiles() {
        val edit = request(requestText("Edit", """{"file_path":"/a.kt","old_string":"x","new_string":"y"}"""))
        val shown = setOf("old_string", "new_string")
        assertEquals(RequestContent.Edit("/a.kt", listOf(TextEdit("x", "y")), shown), edit.content)
        val edits = """[{"old_string":"1","new_string":""},{"old_string":"2","new_string":"3"}]"""
        val several = request(requestText("MultiEdit", """{"file_path":"/a","edits":$edits}"""))
        assertEquals(2, assertIs<RequestContent.Edit>(several.content).edits.size)
        val file = request(requestText("Write", """{"file_path":"/n","content":""}"""))
        assertEquals(RequestContent.NewContent("/n"), file.content)
        val odd = request(requestText("Edit", """{"file_path":"/a.kt","old_string":1}"""))
        assertEquals(RequestContent.Tool("/a.kt"), odd.content)
    }

    @Test
    fun readsQuestionsOrLeavesThemToTheTerminal() {
        fun ask(questions: String) = read(requestText(QUESTION_TOOL, """{"questions":$questions}"""))
        val options = """[{"label":"A","description":"d"},{"label":"B"}]"""
        val one = """{"question":"Which?","header":"H","options":$options,"multiSelect":true}"""
        val read = assertIs<RequestContent.Questions>(assertNotNull(ask("[$one]")).content)
        assertEquals(listOf("A", "B"), read.questions.single().options.map { it.label })
        assertEquals(true, read.questions.single().multiple)
        val unanswerable = listOf(
            "[]",
            "null",
            "[$one,$one]",
            """[{"question":" "}]""",
            """[{"question":"q","options":[{"label":""}]}]""",
        )
        unanswerable.forEach { assertNull(ask(it), it) }
    }

    @Test
    fun aPlanIsReviewedAndNeverHasAProposal() {
        val plan = request(requestText(PLAN_TOOL, """{"plan":"# P"}""", ""","permission_suggestions":$NPM_RULE"""))
        assertEquals(RequestContent.Plan("# P", setOf("plan")), plan.content)
        assertEquals(DecisionKind.PlanReview, plan.decision.kind)
        assertNull(plan.proposal)
        assertNull(read(requestText(PLAN_TOOL, "{}")))
    }
}
