package com.vibeskoding.familiar.core.digest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// reason: the escape sequences are the test data (control characters, JSON escapes)
@Suppress("StringShouldBeRawString")
class DigestJsonReaderTest {
    private fun read(text: String): DigestJson? = DigestJsonReader.read(text)

    private fun members(text: String): Map<String, DigestJson> = (read(text) as DigestJson.Obj).members

    @Test
    fun textThatIsNotJsonIsRefused() {
        val refused = listOf(
            "", " ", "{", "}", "[", "{\"a\"}", "{\"a\":}", "{\"a\":1,}", "[1,]", "[,1]", "{,}", "{'a':1}", "{a:1}",
            "[01]", "[+1]", "[1.]", "[.5]", "[0x1]", "[1e]", "[1e+]", "[-]", "[--1]", "[NaN]", "[Infinity]", "[True]",
            "[tru]", "[nul]", "{\"a\":1} x", "{} {}", "/*c*/{}", "{\"a\":1 \"b\":2}", "{\"a\" 1}", "\"abc", "\"a\nb\"",
            "\"a\tb\"", "\"\\x\"", "\"\\u12\"", "\"\\u12G4\"", "\"\\", "\ufeff{}", "\u00a0{}", "{}\u00a0", "{}\u2028",
        )
        for (text in refused) assertNull(read(text), text)
    }

    @Test
    fun textThatIsJsonIsRead() {
        val accepted = listOf(
            "{}", "[]", "0", "-0", "1.5e-3", "1E+2", "\"\"", "null", "true", "false",
            " \t\r\n[ 1 , 2 ]\n", "{\"a\":{\"b\":[]}}",
        )
        for (text in accepted) assertNotNull(read(text), text)
    }

    @Test
    fun numbersAreDoublesLikeInJavaScript() {
        assertEquals(DigestJson.Num(7.0), members("{\"n\":7.0}")["n"])
        assertEquals(DigestJson.Num(10.0), members("{\"n\":1e1}")["n"])
        assertEquals(DigestJson.Num(9.007199254740992E15), members("{\"n\":9007199254740993}")["n"])
        assertEquals(DigestJson.Num(Double.POSITIVE_INFINITY), members("{\"n\":1e400}")["n"])
        assertEquals(DigestJson.Num(-0.0), members("{\"n\":-0}")["n"])
    }

    @Test
    fun aRepeatedMemberNameIsRefusedAnywhere() {
        assertNull(read("{\"a\":1,\"a\":1}"))
        assertNull(read("{\"a\":{\"b\":1,\"b\":2}}"))
        assertNull(read("[{\"a\":1,\"a\":2}]"))
        assertNull(read("{\"\":1,\"\":2}"))
        assertNull(read("{\"id\":1,\"\\u0069d\":2}"), "names are compared after unescaping")
        assertNotNull(read("{\"a\":1,\"A\":2}"), "names are case sensitive")
        assertNotNull(read("[{\"a\":1},{\"a\":2}]"), "one name in two objects is fine")
    }

    @Test
    fun nestingOf256IsReadAnd257IsNot() {
        fun nested(levels: Int) = "[".repeat(levels) + "]".repeat(levels)
        assertNotNull(read(nested(MAX_DIGEST_JSON_DEPTH)))
        assertNull(read(nested(MAX_DIGEST_JSON_DEPTH + 1)))
        assertNull(read(nested(100_000)), "a very deep text is refused without a stack overflow")
        assertNotNull(read("{\"a\":".repeat(MAX_DIGEST_JSON_DEPTH) + "1" + "}".repeat(MAX_DIGEST_JSON_DEPTH)))
        assertNull(read("{\"a\":".repeat(MAX_DIGEST_JSON_DEPTH + 1) + "1" + "}".repeat(MAX_DIGEST_JSON_DEPTH + 1)))
    }

    @Test
    fun aDuplicateKeyThatHidesDeepNestingIsStillRefused() {
        assertNull(read("{\"x\":" + "[".repeat(300) + "]".repeat(300) + ",\"x\":1}"))
    }

    @Test
    fun stringsKeepEscapesSurrogatesAndSeparators() {
        assertEquals(
            DigestJson.Text("caf\u00e9 / \b\u000c\n\r\t \" \\"),
            read("\"caf\\u00E9 \\/ \\b\\f\\n\\r\\t \\\" \\\\\""),
        )
        assertEquals(DigestJson.Text("\ud800"), read("\"\\ud800\""), "a lone surrogate written as an escape is kept")
        assertEquals(DigestJson.Text("\ud83d\ude00"), read("\"\\ud83d\\ude00\""))
        assertEquals(
            DigestJson.Text("a\u2028b\u0085c"),
            read("\"a\u2028b\u0085c\""),
            "U+2028 and U+0085 are allowed raw",
        )
    }

    @Test
    fun aHugeFlatDocumentIsReadInOnePass() {
        val items = (0 until 200_000).joinToString(",") { "{\"kind\":\"x\",\"i\":$it}" }
        val array = read("[$items]") as DigestJson.Arr
        assertEquals(200_000, array.items.size)
    }
}
