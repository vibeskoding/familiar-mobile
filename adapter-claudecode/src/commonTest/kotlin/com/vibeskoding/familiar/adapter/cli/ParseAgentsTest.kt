package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ParseAgentsTest {
    private companion object {
        const val BYTE_ORDER_MARK = '\uFEFF'
    }

    private fun entries(text: String): List<JsonObject> =
        assertIs<Outcome.Success<List<JsonObject>>>(parseAgents(text)).value

    private fun errorOf(text: String): AgentsError? = parseAgents(text).errorOrNull()

    @Test
    fun anEmptyArrayHasNoEntries() {
        assertEquals(emptyList(), entries("[]"))
        assertEquals(emptyList(), entries("  [ ]\n"))
    }

    @Test
    fun keepsObjectEntriesInOrderWithEveryField() {
        val rows = entries("""[{"id":"a","future":{"k":[1,2]}},{"id":"b"}]""")
        assertEquals(listOf("a", "b"), rows.map { (it["id"] as JsonPrimitive).content })
        assertEquals(setOf("id", "future"), rows[0].keys)
    }

    @Test
    fun dropsEntriesThatAreNotObjects() {
        assertEquals(1, entries("""[null,1,"x",true,[{"a":1}],{"a":1}]""").size)
    }

    @Test
    fun theLastDuplicateKeyWins() {
        assertEquals("2", (entries("""[{"a":1,"a":2}]""").single()["a"] as JsonPrimitive).content)
    }

    @Test
    fun valuesThatAreNotArraysAreNotArrays() {
        for (text in listOf("{}", "null", "\"x\"", "1", "true", """{"agents":[]}""")) {
            assertEquals(AgentsError.NotArray, errorOf(text), text)
        }
    }

    @Test
    fun textThatIsNotJsonIsNotJson() {
        val bad = listOf(
            "", " ", "not json", "[", "]", """[{"id":"a"""", "[1,]", """[{"a":1,}]""", "[1 2]",
            "// c []", "/* c */[]", "[]]", "[] []", "'[]'", BYTE_ORDER_MARK + "[]",
        )
        for (text in bad) assertEquals(AgentsError.NotJson, errorOf(text), "<$text>")
    }

    @Test
    fun theSizeLimitIsExact() {
        val atLimit = "[]" + " ".repeat(MAX_AGENTS_OUTPUT_CHARS - 2)
        assertEquals(MAX_AGENTS_OUTPUT_CHARS, atLimit.length)
        assertEquals(emptyList(), entries(atLimit))
        assertEquals(AgentsError.TooLarge(MAX_AGENTS_OUTPUT_CHARS), errorOf("$atLimit "))
    }

    @Test
    fun anOversizedOutputIsRefusedWithoutBeingParsed() {
        val notJsonAndHuge = "x".repeat(MAX_AGENTS_OUTPUT_CHARS + 1)
        assertEquals(AgentsError.TooLarge(MAX_AGENTS_OUTPUT_CHARS), errorOf(notJsonAndHuge))
    }

    @Test
    fun ordinaryNestingParses() {
        val depth = 100
        assertEquals(emptyList(), entries("[".repeat(depth) + "]".repeat(depth)))
    }

    @Test
    fun nestingBeyondTheLibraryLimitIsNotJsonNotACrash() {
        val depth = MAX_AGENTS_OUTPUT_CHARS / 2
        assertEquals(AgentsError.NotJson, errorOf("[".repeat(depth) + "]".repeat(depth)))
        assertEquals(AgentsError.NotJson, errorOf("[".repeat(MAX_AGENTS_OUTPUT_CHARS)))
    }

    @Test
    fun aBareWordIsAPrimitiveNotAnEntry() {
        assertEquals(1, entries("""[NaN, abc, 01, {"a":1}]""").size)
    }

    @Test
    fun unicodeAndEscapesSurvive() {
        val name = entries("""[{"name":"日本語 😀 \u00e9 \ud83d\ude00"}]""").single()["name"]
        assertEquals("日本語 😀 é 😀", (name as JsonPrimitive).content)
    }

    @Test
    fun aTypeNamedByTheTextIsJustData() {
        val rows = entries("""[{"type":"kotlin.Any","class":"java.lang.Runtime","${'$'}type":"x"}]""")
        assertTrue(rows.single().keys.containsAll(listOf("type", "class", "${'$'}type")))
    }
}
