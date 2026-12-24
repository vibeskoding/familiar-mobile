package com.vibeskoding.familiar.core.computer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val RANGE = TestedRange(floor = CliVersion(2, 1, 139), lastTested = CliVersion(2, 1, 357))

class CliVersionTest {
    @Test
    fun theStartOfWhatIsPrintedIsTheVersion() {
        assertEquals(CliVersion(2, 1, 357), CliVersion.of("2.1.357 (Claude Code)"))
        assertEquals(CliVersion(10, 0, 0), CliVersion.of("  10.0.0\n"))
    }

    @Test
    fun anythingElseIsNoVersion() {
        listOf("", "claude 2.1.357", "2.1", "2.1.357-beta", "2.1.357.1", "1234567890.1.1", "v2.1.357")
            .forEach { assertNull(CliVersion.of(it), it) }
    }

    @Test
    fun theEndsOfTheRangeBelongToIt() {
        assertEquals(VersionVerdict.BelowFloor(CliVersion(2, 1, 138)), RANGE.verdict(CliVersion(2, 1, 138)))
        assertEquals(VersionVerdict.Tested(CliVersion(2, 1, 139)), RANGE.verdict(CliVersion(2, 1, 139)))
        assertEquals(VersionVerdict.Tested(CliVersion(2, 1, 357)), RANGE.verdict(CliVersion(2, 1, 357)))
        assertEquals(VersionVerdict.Newer(CliVersion(2, 1, 358)), RANGE.verdict(CliVersion(2, 1, 358)))
        assertEquals(VersionVerdict.Newer(CliVersion(3, 0, 0)), RANGE.verdict(CliVersion(3, 0, 0)))
        assertEquals(VersionVerdict.BelowFloor(CliVersion(1, 9, 999)), RANGE.verdict(CliVersion(1, 9, 999)))
        assertEquals(VersionVerdict.Unknown, RANGE.verdict(null))
    }
}
