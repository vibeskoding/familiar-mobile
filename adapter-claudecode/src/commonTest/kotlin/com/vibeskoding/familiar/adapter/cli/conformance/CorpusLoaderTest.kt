package com.vibeskoding.familiar.adapter.cli.conformance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CorpusLoaderTest {
    private fun suite(cases: String, function: String = "demo", extra: String = ""): String =
        """{"schema":1,"function":"$function","cases":[$cases]$extra}"""

    private fun host(suiteText: String, vararg more: Pair<String, String>): InMemoryHost =
        InMemoryHost(mapOf("cases/demo.json" to suiteText) + more)

    private fun load(host: InMemoryHost): List<Suite> = host.loadCorpus()

    private fun rejected(host: InMemoryHost): String = assertFailsWith<CorpusException> { load(host) }.message.orEmpty()

    @Test
    fun loadsOkAndErrorCases() {
        val text = suite(
            """{"id":"a","input":["x",null],"expect":{"ok":"y"}},""" +
                """{"id":"b-2","input":[],"expect":{"error":"not-array"}}""",
        )
        val loaded = load(host(text)).single()
        assertEquals("demo", loaded.function)
        assertEquals(Case("a", listOf(Json.Str("x"), Json.Null), Expectation.Ok(Json.Str("y"))), loaded.cases[0])
        assertEquals(Case("b-2", emptyList(), Expectation.Error("not-array")), loaded.cases[1])
    }

    @Test
    fun okNullIsAnExpectation() {
        val loaded = load(host(suite("""{"id":"a","input":[],"expect":{"ok":null}}"""))).single()
        assertEquals(Expectation.Ok(Json.Null), loaded.cases.single().expect)
    }

    @Test
    fun filesAreDirectivesReplacedAnywhereInInputAndExpectation() {
        val text = suite(
            """{"id":"a","input":[{"k":[{"${'$'}file":"fixtures/t.txt"}]}],""" +
                """"expect":{"ok":{"${'$'}json":"fixtures/d.json"}}}""",
        )
        val loaded =
            load(host(text, "fixtures/t.txt" to "line\n", "fixtures/d.json" to """{"n":[1]}""")).single().cases.single()
        assertEquals(listOf<Json>(Json.Obj(mapOf("k" to Json.Arr(listOf(Json.Str("line\n")))))), loaded.input)
        assertEquals(Expectation.Ok(Json.Obj(mapOf("n" to Json.Arr(listOf(Json.Num(1.0)))))), loaded.expect)
    }

    @Test
    fun rejectsUnsafeFixturePaths() {
        val paths = listOf("../x", "a/../x", "/etc/x", "a//b", "./a", "a\\b", "", "fixtures/")
        for (path in paths) {
            val text = suite("""{"id":"a","input":[{"${'$'}file":"$path"}],"expect":{"ok":1}}""".replace("\\", "\\\\"))
            assertTrue(rejected(host(text)).isNotEmpty(), "should reject <$path>")
        }
    }

    @Test
    fun rejectsMissingAndOversizedFixtures() {
        val text = suite("""{"id":"a","input":[{"${'$'}file":"fixtures/t.txt"}],"expect":{"ok":1}}""")
        assertTrue(rejected(host(text)).contains("not a regular file"))
        assertTrue(rejected(host(text, "fixtures/t.txt" to "x".repeat(MAX_FILE_BYTES + 1))).contains("over"))
        assertEquals(1, load(host(text, "fixtures/t.txt" to "x".repeat(MAX_FILE_BYTES))).size)
    }

    @Test
    fun rejectsUnknownAndMixedDirectives() {
        val unknown = suite("""{"id":"a","input":[{"${'$'}env":"HOME"}],"expect":{"ok":1}}""")
        assertTrue(rejected(host(unknown)).contains("directive"))
        val mixed = suite("""{"id":"a","input":[{"${'$'}file":"fixtures/t.txt","x":1}],"expect":{"ok":1}}""")
        assertTrue(rejected(host(mixed, "fixtures/t.txt" to "t")).contains("directive"))
    }

    @Test
    fun rejectsBrokenFixtureJson() {
        val text = suite("""{"id":"a","input":[{"${'$'}json":"fixtures/d.json"}],"expect":{"ok":1}}""")
        assertTrue(rejected(host(text, "fixtures/d.json" to "{")).contains("not JSON"))
    }

    @Test
    fun rejectsBadSuites() {
        val ok = """{"id":"a","input":[],"expect":{"ok":1}}"""
        val bad = mapOf(
            "schema 2" to """{"schema":2,"function":"demo","cases":[$ok]}""",
            "no schema" to """{"function":"demo","cases":[$ok]}""",
            "name mismatch" to suite(ok, function = "other"),
            "bad function name" to suite(ok, function = "1x"),
            "no cases" to suite(""),
            "not an object" to "[]",
            "not json" to "nope",
            "cases not array" to """{"schema":1,"function":"demo","cases":{}}""",
        )
        for ((label, text) in bad) assertTrue(rejected(host(text)).isNotEmpty(), label)
    }

    @Test
    fun rejectsBadCases() {
        val bad = mapOf(
            "upper-case id" to """{"id":"A","input":[],"expect":{"ok":1}}""",
            "leading dash id" to """{"id":"-a","input":[],"expect":{"ok":1}}""",
            "numeric id" to """{"id":1,"input":[],"expect":{"ok":1}}""",
            "input not array" to """{"id":"a","input":{},"expect":{"ok":1}}""",
            "no input" to """{"id":"a","expect":{"ok":1}}""",
            "no expect" to """{"id":"a","input":[]}""",
            "both ok and error" to """{"id":"a","input":[],"expect":{"ok":1,"error":"not-array"}}""",
            "neither ok nor error" to """{"id":"a","input":[],"expect":{}}""",
            "unknown error code" to """{"id":"a","input":[],"expect":{"error":"boom"}}""",
            "case not object" to "1",
        )
        for ((label, case) in bad) assertTrue(rejected(host(suite(case))).isNotEmpty(), label)
    }

    @Test
    fun rejectsDuplicateIds() {
        val case = """{"id":"a","input":[],"expect":{"ok":1}}"""
        assertTrue(rejected(host(suite("$case,$case"))).contains("duplicate"))
    }

    @Test
    fun ignoresFilesThatAreNotSuites() {
        val files = mapOf(
            "cases/demo.json" to suite("""{"id":"a","input":[],"expect":{"ok":1}}"""),
            "cases/notes.txt" to "x",
        )
        assertEquals(listOf("demo"), load(InMemoryHost(files)).map { it.function })
    }
}
