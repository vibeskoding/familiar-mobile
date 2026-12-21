package com.vibeskoding.familiar.adapter.cli.conformance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// reason: the escape sequences are the test data (control characters, JSON escapes)
@Suppress("StringShouldBeRawString")
class JsonReaderTest {
    private fun parse(text: String): Json = JsonReader.parse(text)

    @Test
    fun readsEveryValueKind() {
        val doc = parse("""{"a":[1,-2.5,1e3,true,false,null],"b":{"c":"d"}}""")
        val expected = Json.Obj(
            mapOf(
                "a" to Json.Arr(
                    listOf(
                        Json.Num(1.0),
                        Json.Num(-2.5),
                        Json.Num(1000.0),
                        Json.Bool(true),
                        Json.Bool(false),
                        Json.Null,
                    ),
                ),
                "b" to Json.Obj(mapOf("c" to Json.Str("d"))),
            ),
        )
        assertEquals(expected, doc)
    }

    @Test
    fun objectEqualityIgnoresKeyOrder() {
        assertEquals(parse("""{"a":1,"b":2}"""), parse("""{"b":2,"a":1}"""))
    }

    @Test
    fun arrayEqualityKeepsOrder() {
        assertEquals(false, parse("[1,2]") == parse("[2,1]"))
    }

    @Test
    fun surroundingWhitespaceIsAllowed() {
        assertEquals(Json.Arr(emptyList()), parse(" \t\r\n[ ] \n"))
    }

    @Test
    fun readsEscapesAndSurrogatePairs() {
        assertEquals(Json.Str("a\"\\/\b\u000c\n\r\tZ"), parse("\"a\\\"\\\\\\/\\b\\f\\n\\r\\tZ\""))
        assertEquals(Json.Str("\uD83D\uDE00"), parse("\"\\ud83d\\ude00\""))
        assertEquals(Json.Str("日本語 😀"), parse("\"日本語 😀\""))
    }

    @Test
    fun lastDuplicateKeyWins() {
        assertEquals(Json.Obj(mapOf("a" to Json.Num(2.0))), parse("""{"a":1,"a":2}"""))
    }

    @Test
    fun rejectsEveryDeviationFromTheGrammar() {
        val bad = listOf(
            "", " ", "[", "]", "{", "[1,]", "[,1]", """{"a":1,}""", "{a:1}", """{"a" 1}""", """{"a":}""",
            "[1 2]", "01", "1.", ".5", "-", "+1", "1e", "tru", "nul", "'a'", "NaN", "[1]]", "[1] x", "// c\n1",
            "\"a", """"\x"""", """"\u12"""", """"\u12G4"""", "\"a\nb\"",
        )
        for (text in bad) assertFailsWith<JsonSyntaxException>("should reject <$text>") { parse(text) }
    }

    @Test
    fun nestingLimitStopsDeepInput() {
        assertFailsWith<JsonSyntaxException> { parse("[".repeat(1000) + "]".repeat(1000)) }
        parse("[".repeat(50) + "]".repeat(50))
    }
}
