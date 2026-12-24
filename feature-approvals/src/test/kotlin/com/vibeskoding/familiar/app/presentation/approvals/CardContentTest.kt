package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.adapter.cli.hooks.RequestReader
import com.vibeskoding.familiar.adapter.cli.hooks.RequestTicket
import com.vibeskoding.familiar.app.adapter.approvals.JvmSha256
import com.vibeskoding.familiar.core.approval.AgentQuestion
import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.QuestionOption
import com.vibeskoding.familiar.core.approval.RequestContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CardContentTest {
    private fun request(tool: String, input: String): ApprovalRequest {
        val text = """{"session_id":"$SESSION","tool_name":"$tool","tool_input":$input}"""
        val ticket = RequestTicket(1, "0".repeat(32), 0)
        return assertNotNull(RequestReader(JvmSha256).read(ticket, text.encodeToByteArray()), input)
    }

    /** Every text that the card draws: the pieces of the reader and, for questions, the parts that the form draws. */
    private fun drawn(request: ApprovalRequest): String {
        val questions = (request.content as? RequestContent.Questions)?.questions.orEmpty()
        val form = questions.flatMap { question ->
            val options = question.options.flatMap { listOf(it.label, it.description.orEmpty()) }
            listOf(question.text, question.header.orEmpty()) + options
        }
        return (inputPieces(request).map { it.text } + form).joinToString("\n")
    }

    /**
     * Everything that is signed is visible before it can be approved. Each input has marks (`M1`, `M2`, ...) in every
     * name and value; one that is on no part of the card fails the test.
     */
    @Test
    fun everyPartOfTheInputIsOnTheCard() {
        val inputs = listOf(
            "Bash" to """{"command":"M1","M2":"M3","timeout":7704,"M5":{"M6":["M7",null]}}""",
            "Edit" to """{"file_path":"M1","old_string":"M2","new_string":"M3","replace_all":true,"M4":"M5"}""",
            "MultiEdit" to """{"file_path":"M1","edits":[{"old_string":"M2","new_string":"M3"}],"M4":"M5"}""",
            "MultiEdit" to """{"file_path":"M1","edits":[{"old_string":"M2","new_string":"M3","M4":"M5"}]}""",
            "MultiEdit" to """{"file_path":"M1","edits":[{"old_string":"M2","new_string":3,"M4":"M5"}]}""",
            "Write" to """{"file_path":"M1","content":"M2","M3":"M4"}""",
            "Write" to """{"file_path":"M1","content":{"M2":"M3"}}""",
            "ExitPlanMode" to """{"plan":"M1","planFilePath":"M2","allowedPrompts":[{"tool":"M3","prompt":"M4"}]}""",
            "AskUserQuestion" to """{"questions":[{"question":"M1","header":"M2","options":[{"label":"M3",""" +
                """"description":"M4"}]}],"metadata":{"M5":"M6"}}""",
            "AskUserQuestion" to """{"questions":[{"question":"M1","options":[{"label":"M2","preview":"M3"}]}]}""",
            "AskUserQuestion" to """{"questions":[{"question":"M1","M2":"M3","options":[]}]}""",
            "AskUserQuestion" to """{"questions":[{"question":"M1","header":["M2"],"options":"M3"}]}""",
            "AskUserQuestion" to """{"questions":[{"question":"M1","options":[{"label":"M2",""" +
                """"description":{"M3":1}}]}]}""",
        )
        inputs.forEach { (tool, input) ->
            val card = drawn(request(tool, input))
            Regex("M[0-9]").findAll(input).map { it.value }.forEach { mark ->
                assertTrue(mark in card, "$tool hides $mark of $input")
            }
        }
        assertTrue("7704" in drawn(request("Bash", inputs.first().second)))
    }

    @Test
    fun aKnownFormIsNotShownTwice() {
        val edit = request("Edit", """{"file_path":"/a","old_string":"M2","new_string":"M3"}""")
        assertEquals(1, inputPieces(edit).count { "M2" in it.text })
        val known = """{"question":"Q","multiSelect":true,"options":[]}"""
        val question = request("AskUserQuestion", """{"questions":[$known]}""")
        assertEquals(emptyList(), inputPieces(question))
    }

    @Test
    fun aPlanKeepsItsCharactersAndCountsWhatItShowsAsCodes() {
        val plan = """# T\u200B\n```\nx\u202E\u202E\n```\nend"""
        val pieces = inputPieces(request("ExitPlanMode", """{"plan":"$plan"}"""))
        val kinds = listOf(PieceKind.PlanHeadingLarge, PieceKind.PlanCode, PieceKind.PlanProse)
        assertEquals(kinds, pieces.map { it.kind })
        val shown = """
            # T\u200B
            ```
            x\u202E\u202E
            ```
            end
        """.trimIndent()
        assertEquals(shown, pieces.joinToString("\n") { it.text })
        assertEquals(listOf(1, 2, 0), pieces.map { it.hidden })
        assertEquals(listOf(null, "x\u202E\u202E", null), pieces.map { it.copy })
    }

    /** A written "\u" of the source is no code of the app and is not counted. */
    @Test
    fun onlyTheCodesOfTheAppAreCounted() {
        val pieces = inputPieces(request("Bash", """{"command":"echo \\u200B \u200B"}"""))
        assertEquals(1, pieces.sumOf { it.hidden })
    }

    @Test
    fun anAnswerKeepsTheOrderOfTheQuestionAndTheOwnWords() {
        val question = AgentQuestion("Q", null, listOf("A", "B", "C").map { QuestionOption(it, null) }, multiple = true)
        val chosen = QuestionChoice().toggled(question, "C").toggled(question, "A").copy(own = " mine ")
        assertEquals("A, C, mine", chosen.answer(question))
        assertEquals("C, mine", chosen.toggled(question, "A").answer(question))
        val single = question.copy(multiple = false)
        assertEquals("B", QuestionChoice(setOf("A"), own = "x").toggled(single, "B").answer(single))
        assertEquals(null, QuestionChoice(own = "  ").answer(question))
        assertEquals(null, answersOf(listOf(question, single), listOf(chosen)))
        assertEquals(null, answersOf(emptyList(), emptyList()))
    }

    @Test
    fun aTitleIsOneShortLine() {
        assertEquals("npm test", shortTarget("\n  npm test\nrm -rf ~"))
        assertEquals(201, shortTarget("x".repeat(300)).length)
        assertEquals("", shortTarget(""))
    }

    private companion object {
        const val SESSION = "7b0c1a52-9f3e-4d21-8a77-0123456789ab"
    }
}
