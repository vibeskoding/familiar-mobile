package com.vibeskoding.familiar.adapter.cli.conformance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class RunnerTest {
    private val suite = Suite(
        "demo",
        listOf(
            Case("ok", listOf(Json.Str("a")), Expectation.Ok(Json.Str("A"))),
            Case("wrong", listOf(Json.Str("a")), Expectation.Ok(Json.Str("B"))),
            Case("fails", listOf(Json.Str("!")), Expectation.Error("invalid-json")),
            Case("fails-differently", listOf(Json.Str("!")), Expectation.Error("not-array")),
            Case("unexpected-error", listOf(Json.Str("!")), Expectation.Ok(Json.Null)),
        ),
    )

    private val upper: CorpusFunction = { args ->
        val text = args.single().asText().orEmpty()
        if (text == "!") Observation.Error("invalid-json") else Observation.Ok(Json.Str(text.uppercase()))
    }

    private fun results(ported: Map<String, CorpusFunction>, notPorted: Map<String, String>): Map<String, CaseResult> =
        runSuite(suite, ported, notPorted).associate { it.caseId to it.result }

    @Test
    fun comparesEachCaseWithItsExpectation() {
        val byCase = results(mapOf("demo" to upper), emptyMap())
        assertEquals(CaseResult.Passed, byCase["ok"])
        assertIs<CaseResult.Failed>(byCase["wrong"])
        assertEquals(CaseResult.Passed, byCase["fails"])
        assertIs<CaseResult.Failed>(byCase["fails-differently"])
        assertIs<CaseResult.Failed>(byCase["unexpected-error"])
    }

    @Test
    fun aDeclaredUnportedFunctionIsSkippedNeverPassed() {
        val runs = runSuite(suite, emptyMap(), mapOf("demo" to "later"))
        assertEquals(suite.cases.size, runs.size)
        assertEquals(setOf<CaseResult>(CaseResult.Skipped("later")), runs.map { it.result }.toSet())
        assertEquals(mapOf("demo" to 5), runs.skippedByFunction())
    }

    @Test
    fun aFunctionWithNeitherAPortNorADeclarationFails() {
        val runs = runSuite(suite, emptyMap(), emptyMap())
        assertEquals(suite.cases.size, runs.count { it.result is CaseResult.Failed })
        assertEquals(emptyMap(), runs.skippedByFunction())
    }

    @Test
    fun aFunctionDeclaredBothWaysFails() {
        val runs = runSuite(suite, mapOf("demo" to upper), mapOf("demo" to "later"))
        assertEquals(suite.cases.size, runs.count { it.result is CaseResult.Failed })
    }

    @Test
    fun aCaseThatDoesNotFitTheFunctionStopsTheRun() {
        val strict: CorpusFunction = { throw InputShapeException("bad shape") }
        assertFailsWith<InputShapeException> { runSuite(suite, mapOf("demo" to strict), emptyMap()) }
    }

    @Test
    fun caseRunsAreNamedByFunctionAndCase() {
        assertEquals("demo/ok", CaseRun("demo", "ok", CaseResult.Passed).name)
    }
}
