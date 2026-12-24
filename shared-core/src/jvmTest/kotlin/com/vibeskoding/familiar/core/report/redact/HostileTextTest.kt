package com.vibeskoding.familiar.core.report.redact

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

private const val LONG = 200_000

/** Far above what one text takes (US-212.3), so a loaded machine passes; a rule that turns quadratic takes minutes. */
private val ceiling = 60.seconds

/** Texts made to be slow, or to need one stack frame for each turn of a group. */
class HostileTextTest {
    private fun redacted(unit: String): String {
        val text = unit.repeat(LONG / unit.length + 1).take(LONG)
        val (redacted, time) = measureTimedValue { Redactor().redact(text) }
        assertTrue(time < ceiling, "$time for $unit")
        return redacted.text
    }

    @Test
    fun longGroupsNeedNoStack() {
        listOf("/a", "%41", "a b c d e ").forEach(::redacted)
        listOf("cookie:| x", "| x", "secrets:|- x|", "- x|", "password:| x| x|").forEach {
            redacted(it.replace('|', '\n'))
        }
    }

    @Test
    fun aSeamAtEveryCharacterIsReadOnce() {
        listOf("a\u0000", "eyJ\u001b[0m", "ghp_\u0000a1\u001b[0mb2\u200b", "password=\u001b[0m").forEach(::redacted)
    }

    @Test
    fun aLongNoteStaysWhole() {
        val note = "word ".repeat(LONG / 5)
        assertEquals(RedactedText(note, emptyMap()), Redactor().redact(note))
    }

    @Test
    fun manyNamesAreFoundAtOnce() {
        val names = KnownNames(List(4_000) { KnownName("name-number-$it", NameKind.Session) })
        val text = "name-number-7 ".repeat(LONG / 14)
        val (redacted, time) = measureTimedValue { Redactor(names).redact(text) }
        assertEquals("[session] ".repeat(LONG / 14), redacted.text)
        assertTrue(time < ceiling, "$time")
    }
}
