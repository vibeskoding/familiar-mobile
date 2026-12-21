package com.vibeskoding.familiar.core.result

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OutcomeTest {
    private sealed interface TestError {
        data class Bad(val code: Int) : TestError
    }

    private sealed interface OtherError {
        data class Wrapped(val inner: String) : OtherError
    }

    private val success: Outcome<Int, TestError> = Outcome.Success(2)
    private val failure: Outcome<Int, TestError> = Outcome.Failure(TestError.Bad(CODE))

    @Test
    fun mapTransformsASuccess() {
        assertEquals(Outcome.Success(TRIPLE_OF_TWO), success.map { it * 3 })
    }

    @Test
    fun mapLeavesAFailureUntouchedAndSkipsTheTransform() {
        var called = false
        val result = failure.map { value ->
            called = true
            value
        }
        assertEquals(failure, result)
        assertEquals(false, called)
    }

    @Test
    fun flatMapChainsSuccessAndShortCircuitsOnFailure() {
        assertEquals(Outcome.Success("2!"), success.flatMap { Outcome.Success("$it!") })
        val chained: Outcome<String, TestError> = failure.flatMap { Outcome.Success("$it!") }
        assertEquals(failure.errorOrNull(), chained.errorOrNull())
        assertEquals(
            Outcome.Failure(TestError.Bad(OTHER_CODE)),
            success.flatMap<Int, TestError, Int> { Outcome.Failure(TestError.Bad(OTHER_CODE)) },
        )
    }

    @Test
    fun mapErrorConvertsOnlyTheFailureBranch() {
        val converted = failure.mapError { OtherError.Wrapped(it.toString()) }
        assertEquals(Outcome.Failure(OtherError.Wrapped("Bad(code=$CODE)")), converted)
        assertEquals(Outcome.Success(2), success.mapError { OtherError.Wrapped(it.toString()) })
    }

    @Test
    fun foldCollapsesBothBranches() {
        assertEquals("ok 2", success.fold({ "ok $it" }, { "err $it" }))
        assertEquals("err Bad(code=$CODE)", failure.fold({ "ok $it" }, { "err $it" }))
    }

    @Test
    fun accessorsExposeTheMatchingBranchOnly() {
        assertEquals(2, success.getOrNull())
        assertNull(failure.getOrNull())
        assertNull(success.errorOrNull())
        assertEquals(TestError.Bad(CODE), failure.errorOrNull())
    }

    @Test
    fun aNullableSuccessValueIsNotConfusedWithAFailure() {
        val nothing: Outcome<String?, TestError> = Outcome.Success(null)
        assertNull(nothing.getOrNull())
        assertNull(nothing.errorOrNull())
    }

    private companion object {
        const val CODE = 7
        const val OTHER_CODE = 9
        const val TRIPLE_OF_TWO = 6
    }
}
