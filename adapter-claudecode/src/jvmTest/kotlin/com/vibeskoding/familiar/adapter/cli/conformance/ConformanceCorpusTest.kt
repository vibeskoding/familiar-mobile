package com.vibeskoding.familiar.adapter.cli.conformance

import org.junit.jupiter.api.Assumptions.abort
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/** TE-08, Kotlin half: the shared corpus in `conformance/` against the Kotlin ports. */
class ConformanceCorpusTest {
    private val host = DirectoryHost.fromProject()
    private val suites = host.loadCorpus()

    @Test
    fun theCorpusFilesMatchTheirManifest() {
        val report = host.verifyManifest()
        assertTrue(report.ok, "corpus differs from MANIFEST.json: $report")
    }

    @Test
    fun everyCorpusFunctionIsPortedOrSkippedByName() {
        val names = suites.map { it.function }.toSet()
        assertEquals(
            emptySet(),
            names - Ported.functions.keys - Ported.NOT_PORTED.keys,
            "functions with neither port nor skip entry",
        )
        assertEquals(emptySet(), Ported.functions.keys - names, "ports for functions that are not in the corpus")
        assertEquals(
            emptySet(),
            Ported.NOT_PORTED.keys - names,
            "skip entries for functions that are not in the corpus",
        )
        assertEquals(
            emptySet(),
            Ported.functions.keys.intersect(Ported.NOT_PORTED.keys),
            "functions both ported and skipped",
        )
    }

    @Test
    fun skippedCasesAreCountedByFunctionName() {
        val skipped = suites.flatMap { runSuite(it, Ported.functions, Ported.NOT_PORTED) }.skippedByFunction()
        assertEquals(mapOf("parseAgents" to 11), skipped)
    }

    @TestFactory
    fun everyCase(): List<DynamicTest> =
        suites.flatMap { suite -> suite.cases.map { case -> caseTest(suite.function, case) } }

    private fun caseTest(function: String, case: Case): DynamicTest = DynamicTest.dynamicTest("$function/${case.id}") {
        val run = runSuite(Suite(function, listOf(case)), Ported.functions, Ported.NOT_PORTED).single()
        when (val result = run.result) {
            CaseResult.Passed -> Unit
            is CaseResult.Failed -> fail(result.detail)
            is CaseResult.Skipped -> abort("not ported: ${result.reason}")
        }
    }
}
