package com.vibeskoding.familiar.core.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionUuidTest {
    private val id = "0b3f1c52-8d4e-4a67-9c21-5e7a1d9f3b48"

    @Test
    fun aCanonicalUuidIsAcceptedInEitherCase() {
        assertTrue(isSessionUuid(id))
        assertTrue(isSessionUuid(id.uppercase()))
        assertTrue(isSessionUuid("00000000-0000-4000-8000-000000000001"))
    }

    @Test
    fun everyOtherShapeIsRejected() {
        val bad = listOf(
            null, "", "u", "-p", "../x", "$id --x", id + "0", id.dropLast(1), id.replace('-', '_'), id.replace("-", ""),
            id.replaceRange(0, 1, "g"), id.replaceRange(35, 36, "\u00e9"), " $id", "$id\n",
            id.replaceRange(
                8,
                9,
                "\u2010",
            ),
        )
        for (candidate in bad) assertFalse(isSessionUuid(candidate), "should reject <$candidate>")
    }

    @Test
    fun theDashesMustSitAtTheirPositions() {
        assertFalse(isSessionUuid(id.replaceRange(8, 9, "a")), "hex digit where the first dash belongs")
        assertFalse(isSessionUuid("0b3f1c5-28d4e-4a67-9c21-5e7a1d9f3b48"), "dashes shifted by one")
        assertFalse(isSessionUuid(id.replaceRange(12, 13, "-")), "a dash inside a group")
    }

    @Test
    fun nonAsciiDigitsAreNotHexDigits() {
        assertFalse(isSessionUuid(id.replaceRange(0, 1, "\u0663")), "Arabic-Indic digit three")
        assertFalse(isSessionUuid(id.replaceRange(0, 1, "\uFF10")), "fullwidth digit zero")
    }
}
