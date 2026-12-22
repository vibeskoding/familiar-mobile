package com.vibeskoding.familiar.core.digest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// reason: the escape sequences are the test data (white space in prompts)
@Suppress("StringShouldBeRawString")
class DigestSessionTest {
    private fun block(items: String) = "```familiar-digest\n{\"v\":1,\"items\":[$items]}\n```"

    private fun question(id: String, vararg labels: String): String {
        val options = labels.joinToString(",") { "{\"label\":\"$it\"}" }
        return "{\"kind\":\"question\",\"id\":\"$id\",\"text\":\"$id?\",\"options\":[$options]}"
    }

    private fun decision(n: Long) = "{\"kind\":\"decision\",\"n\":$n,\"text\":\"d$n\"}"

    private fun session(vararg replies: String) = DigestSession().also { session ->
        replies.forEachIndexed { index, text -> session.addReply("a${index + 1}", text) }
    }

    private fun DigestSession.states() = rows().map { it.key to it.state }

    @Test
    fun undoNumberReadsTheFormsTheSpecNames() {
        val forms = listOf(
            "undo #3" to 3L, "Undo 3" to 3L, "UNDO   #3" to 3L, "undo\t#3" to 3L, "undo\u00a0#3" to 3L,
            "undo #0003" to 3L, "undo #3, #5" to 3L, "undo #9007199254740991" to 9007199254740991L,
            "undo #9007199254740992" to 0L, "undo #9007199254740993" to 0L, "undo #${"9".repeat(40)}" to 0L,
            "undo #0" to 0L, "undo #" to 0L, "undo" to 0L, "undo3" to 0L, "undo#3" to 0L, "please undo #3" to 0L,
            "undo #\u0663" to 0L, "und #33" to 0L,
        )
        for ((text, want) in forms) assertEquals(want, undoNumber(text, 0), text)
    }

    @Test
    fun aPromptAnswersTheQuestionWhoseIdItStartsWith() {
        val s = session(block(question("O-4", "yes", "no")))
        for (text in listOf("O-44: yes", "o-4: yes", "x O-4: yes", "\u200bO-4: yes", "O-4\n: yes", "O-4\u00a0: yes")) {
            s.addPrompt(text, own = true)
        }
        assertEquals(listOf("q:O-4" to DigestState.Open), s.states())
        s.addPrompt("  \n O-4 \t: \t\u00a0x ", own = false)
        assertEquals(listOf("q:O-4" to DigestState.Elsewhere), s.states())
        assertEquals("\u00a0x ", s.rows().single().answer)
    }

    @Test
    fun theLongestMatchingIdWinsAndAnIdMayEndWithAColon() {
        val s = session(block(question("O-4", "a") + "," + question("O-4:b", "a") + "," + question("A:", "a")))
        s.addPrompt("O-4:b: x", own = true)
        s.addPrompt("A: x", own = true)
        s.addPrompt("O-4: y", own = true)
        s.addPrompt("A:: z", own = true)
        assertEquals(mapOf("q:O-4" to "y", "q:O-4:b" to "x", "q:A:" to "z"), s.rows().associate { it.key to it.answer })
    }

    @Test
    fun aPromptAnswersAtMostOneItem() {
        val s = session(block(question("A", "x") + "," + decision(1)))
        s.addPrompt("A: undo #1", own = true)
        assertEquals(listOf("q:A" to DigestState.Answered, "d:1" to DigestState.Open), s.states())
        s.addPrompt("undo #1", own = true)
        assertEquals(listOf("q:A" to DigestState.Answered, "d:1" to DigestState.Undone), s.states())
    }

    @Test
    fun aKeyAskedAgainSupersedesAnOpenRevisionButNotAnAnsweredOne() {
        val s = session(block(question("A", "x")), block(question("A", "y")))
        assertEquals(listOf(DigestState.Open, DigestState.Superseded), s.rows().map { it.state })
        val answered = session(block(question("A", "x")))
        answered.addPrompt("A: x", own = true)
        answered.addReply("a2", block(question("A", "y")))
        assertEquals(listOf(DigestState.Open, DigestState.Answered), answered.rows().map { it.state })
    }

    @Test
    fun aClickOnItsWayForAnOlderRevisionMarksTheNewOneStale() {
        val s = session(block(question("A", "x")))
        s.markSent("q:A", "a1")
        s.addReply("a2", block(question("A", "y")))
        s.addPrompt("A: x", own = true)
        assertEquals(listOf(DigestState.Open, DigestState.Superseded), s.rows().map { it.state })
        assertEquals(true, s.rows().first().stale)
        s.addPrompt("A: y", own = true)
        assertEquals(DigestState.Answered, s.rows().first().state)
        assertEquals(false, s.rows().first().stale)
    }

    @Test
    fun seenAppliesToOneRevisionOfADecisionAndLeavesTheCount() {
        val s = session(block(decision(7)), block(decision(7)))
        s.markSeen("d:7", "a1")
        s.markSeen("q:A", "a2")
        assertEquals(DigestCounts(waiting = 0, decided = 1), s.counts())
        assertEquals(listOf(DigestState.Open, DigestState.Superseded), s.rows().map { it.state })
        s.markSeen("d:7", "a2")
        assertEquals(DigestCounts(0, 0), s.counts())
        assertEquals(DigestState.Seen, s.rows().first().state)
    }

    @Test
    fun aRowCarriesTheSendTextAndTheComposerFlagPerOption() {
        val s = session(block(question("O-4", "yes", "@src/a.js", "a\u200bb", "/compact")))
        val body = s.rows().single().body as RowBody.Question
        assertEquals(listOf("O-4: yes", "O-4: @src/a.js", null, "O-4: /compact"), body.options.map { it.send })
        assertEquals(listOf(false, true, false, true), body.options.map { it.needsComposer })
        assertEquals(listOf(true, true, false, true), body.options.map { it.safe })
    }

    @Test
    fun aDecisionThatCannotBeUndoneHasNoUndoText() {
        val s = session(block("{\"kind\":\"decision\",\"n\":3,\"text\":\"d\",\"undoable\":false}"))
        assertNull((s.rows().single().body as RowBody.Decision).undoText)
    }

    @Test
    fun aHugeSessionIsReadInLinearTime() {
        val s = DigestSession()
        for (i in 1..20_000) s.addReply("a$i", block(question("Q$i", "yes") + "," + decision(i.toLong())))
        for (i in 1..20_000) s.addPrompt("Q$i: yes", own = true)
        assertEquals(DigestCounts(waiting = 0, decided = 20_000), s.counts())
        assertEquals(40_000, s.rows().size)
    }
}
