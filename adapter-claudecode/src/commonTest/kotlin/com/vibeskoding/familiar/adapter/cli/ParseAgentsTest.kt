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
        const val NO_BREAK_SPACE = '\u00A0'
        const val NUL = '\u0000'
        const val CONTROL = '\u0001'
        const val DELETE = '\u007F'
        const val FORM_FEED = '\u000C'
        const val VERTICAL_TAB = '\u000B'
        const val BACKSPACE = '\b'
        const val TAB = '\t'
        const val CR = '\r'
        const val LF = '\n'
        const val QUOTE = '"'
        const val BACKSLASH = '\\'
        const val LONE_SURROGATE = '\uD800'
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
        assertEquals(1, entries("""[null,1,"x",true,[{"a":1}],[],{"a":1}]""").size)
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
    fun theNestingLimitIsExact() {
        assertEquals(emptyList(), entries("[".repeat(MAX_JSON_DEPTH) + "]".repeat(MAX_JSON_DEPTH)))
        assertEquals(AgentsError.NotJson, errorOf("[".repeat(MAX_JSON_DEPTH + 1) + "]".repeat(MAX_JSON_DEPTH + 1)))
        val objects = """{"a":""".repeat(MAX_JSON_DEPTH) + "1" + "}".repeat(MAX_JSON_DEPTH)
        assertEquals(AgentsError.NotArray, errorOf(objects))
        val tooDeep = """{"a":""".repeat(MAX_JSON_DEPTH + 1) + "1" + "}".repeat(MAX_JSON_DEPTH + 1)
        assertEquals(AgentsError.NotJson, errorOf(tooDeep))
    }

    @Test
    fun nestingIsCountedOnTheTextEvenWhenADuplicateKeyDiscardsTheDeepValue() {
        fun hidden(levels: Int) = """[{"a":""" + "[".repeat(levels) + "]".repeat(levels) + ""","a":1}]"""
        assertEquals(1, entries(hidden(MAX_JSON_DEPTH - 2)).size)
        assertEquals(AgentsError.NotJson, errorOf(hidden(MAX_JSON_DEPTH - 1)))
    }

    @Test
    fun nestingBeyondTheLimitIsNotJsonNotACrash() {
        val depth = MAX_AGENTS_OUTPUT_CHARS / 2
        assertEquals(AgentsError.NotJson, errorOf("[".repeat(depth) + "]".repeat(depth)))
        assertEquals(AgentsError.NotJson, errorOf("[".repeat(MAX_AGENTS_OUTPUT_CHARS)))
    }

    @Test
    fun textThatIsLooserThanRfc8259IsNotJson() {
        val bad = listOf(
            "[NaN]", "[abc]", "abc", """[{"state":working}]""", "[null,tru]", "[nul]", "[truex]", "[True]",
            "[01]", """[{"pid":01}]""", """[{"pid":0x10}]""", "[1.]", "[.5]", "[+1]", "[-]", "[1e]", "[1e+]", "[1.5.2]",
            "[Infinity]", "[-Infinity]", "0x10", "1e3$BYTE_ORDER_MARK",
            """["a${TAB}b"]""", """["a${CONTROL}b"]""", """["a${LF}b"]""", """["abc]""",
            """["\x41"]""", """["\u00"]""", """["\u00g0"]""", """["\"]""",
            "[1,]", "[,1]", "[,]", "[{,}]", """[{"a"}]""", """[{"a":}]""", """[{"a" 1}]""", "[{1:2}]", "['a']",
            "[] x", "[]$NUL", "[]$NO_BREAK_SPACE", "$NO_BREAK_SPACE[]", "[]$VERTICAL_TAB", "[$FORM_FEED]", "[] // c",
        )
        for (text in bad) assertEquals(AgentsError.NotJson, errorOf(text), "<$text>")
    }

    @Test
    fun theWholeRfc8259GrammarIsAccepted() {
        val numbers = entries("""[{"a":0,"b":-1,"c":1.5e+3,"d":1E-2,"e":-0.5,"f":10,"g":1e0}]""").single()
        assertEquals(7, numbers.size)
        val escaped = entries("""[{"a":"\" \\ \/ \b \f \n \r \t \u00E9 \uD83D\uDE00 \uD800"}]""").single()["a"]
        val decoded = "$QUOTE $BACKSLASH / $BACKSPACE $FORM_FEED $LF $CR $TAB \u00E9 \uD83D\uDE00 $LONE_SURROGATE"
        assertEquals(decoded, (escaped as JsonPrimitive).content)
        assertEquals(2, entries(""" $TAB$CR$LF[ $LF{"a":1}$TAB,$CR{"b":2} ]$LF """).size)
        assertEquals(1, entries("""[{"a":"$DELETE $BYTE_ORDER_MARK"}]""").size)
        assertEquals(1, entries("""[{"a":{"b":[true,false,null,{}]}}]""").size)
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
