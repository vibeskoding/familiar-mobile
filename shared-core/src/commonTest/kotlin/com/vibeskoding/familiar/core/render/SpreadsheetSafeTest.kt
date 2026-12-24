@file:Suppress("StringShouldBeRawString") // reason: the line breaks are the data under test

package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals

private const val LONG = 200_000

class SpreadsheetSafeTest {
    @Test
    fun everyFieldOfACsvBlockIsMadeTextHoweverBrokenItIs() {
        assertEquals("a,\"'=1\n'+cmd;b", spreadsheetSafe("csv", "a,\"=1\n+cmd;b"))
        assertEquals("a\t'@x", spreadsheetSafe("TSV", "a\t@x"))
        assertEquals("\"\n\"\"\n,,", spreadsheetSafe("csv", "\"\n\"\"\n,,"))
        assertEquals("", spreadsheetSafe("csv", ""))
    }

    @Test
    fun otherCodeAndPlainNumbersStayAsWritten() {
        assertEquals("=1+1", spreadsheetSafe("kotlin", "=1+1"))
        assertEquals("=1+1", spreadsheetSafe(null, "=1+1"))
        assertEquals("-1,2.5,3%", spreadsheetSafe("csv", "-1,2.5,3%"))
    }

    @Test
    fun aVeryLongLineIsGuardedWithoutRunningOutOfStack() {
        val number = "-1" + ",1".repeat(LONG)
        val formula = "+1" + ";1".repeat(LONG) + "x"

        assertEquals(number, spreadsheetSafe("csv", number))
        assertEquals("'$formula", spreadsheetSafe("csv", formula))
    }
}
