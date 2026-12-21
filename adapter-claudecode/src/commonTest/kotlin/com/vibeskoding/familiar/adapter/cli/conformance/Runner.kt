package com.vibeskoding.familiar.adapter.cli.conformance

/** The outcome of one case. */
internal sealed interface CaseResult {
    data object Passed : CaseResult

    data class Failed(val detail: String) : CaseResult

    /** The function has no port yet and is declared in the skip list; never a pass. */
    data class Skipped(val reason: String) : CaseResult
}

internal data class CaseRun(val function: String, val caseId: String, val result: CaseResult) {
    val name: String get() = "$function/$caseId"
}

/** Compares what [function] does with the expectation of [case]; an [InputShapeException] fails the test. */
internal fun runCase(function: CorpusFunction, case: Case): CaseResult {
    val actual = function(case.input)
    val matches = when (val expected = case.expect) {
        is Expectation.Ok -> actual == Observation.Ok(expected.value)
        is Expectation.Error -> actual == Observation.Error(expected.code)
    }
    return if (matches) CaseResult.Passed else CaseResult.Failed("expected ${case.expect}, got $actual")
}

/**
 * Runs every case of [suite]. A function with a port runs; one in [notPorted] is skipped with its reason; any other
 * function fails every case, so a function added to the corpus can never be passed over silently. O(cases).
 */
internal fun runSuite(
    suite: Suite,
    ported: Map<String, CorpusFunction>,
    notPorted: Map<String, String>,
): List<CaseRun> {
    val function = ported[suite.function]
    val reason = notPorted[suite.function]
    return suite.cases.map { case ->
        val result = when {
            function != null && reason != null -> CaseResult.Failed("declared both ported and not ported")
            function != null -> runCase(function, case)
            reason != null -> CaseResult.Skipped(reason)
            else -> CaseResult.Failed("no port and not declared as skipped")
        }
        CaseRun(suite.function, case.id, result)
    }
}

/** Skipped case counts by function name. */
internal fun List<CaseRun>.skippedByFunction(): Map<String, Int> =
    filter { it.result is CaseResult.Skipped }.groupingBy { it.function }.eachCount()
