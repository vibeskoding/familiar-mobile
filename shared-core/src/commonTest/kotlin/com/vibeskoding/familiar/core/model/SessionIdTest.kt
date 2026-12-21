package com.vibeskoding.familiar.core.model

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionIdTest {
    @Test
    fun acceptsUuidAndHexIdentifiers() {
        assertEquals(
            "0b1d2c3e-4f50-4a6b-8c7d-9e0f1a2b3c4d",
            SessionId.parse("0b1d2c3e-4f50-4a6b-8c7d-9e0f1a2b3c4d").getOrNull()?.value,
        )
        assertEquals("a1b2c3", SessionId.parse("a1b2c3").getOrNull()?.value)
        assertEquals("A_b-9", SessionId.parse("A_b-9").getOrNull()?.value)
    }

    @Test
    fun rejectsAnEmptyIdentifier() {
        assertEquals(IdError.Blank, SessionId.parse("").errorOrNull())
    }

    @Test
    fun enforcesTheLengthCapAtTheBoundary() {
        assertEquals(
            "a".repeat(SessionId.MAX_LENGTH),
            SessionId.parse("a".repeat(SessionId.MAX_LENGTH)).getOrNull()?.value,
        )
        assertEquals(
            IdError.TooLong(SessionId.MAX_LENGTH),
            SessionId.parse("a".repeat(SessionId.MAX_LENGTH + 1)).errorOrNull(),
        )
    }

    @Test
    fun rejectsPathTraversalAndSeparators() {
        assertEquals(IdError.IllegalCharacter(0), SessionId.parse("../etc").errorOrNull())
        assertEquals(IdError.IllegalCharacter(1), SessionId.parse("a/b").errorOrNull())
        assertEquals(IdError.IllegalCharacter(1), SessionId.parse("a.b").errorOrNull())
        assertEquals(IdError.IllegalCharacter(1), SessionId.parse("a\\b").errorOrNull())
    }

    @Test
    fun rejectsControlWhitespaceBidiAndNonAsciiCharacters() {
        for (raw in listOf("a b", "a\nb", "a\u0000b", "a\u202Eb", "\u00E9a", "\uD83D\uDE00")) {
            assertNull(SessionId.parse(raw).getOrNull(), "should reject ${raw.length} chars")
        }
    }

    @Test
    fun reportsTheIndexOfTheFirstIllegalCharacter() {
        val result = SessionId.parse("ok-id!bad?")
        assertEquals(Outcome.Failure(IdError.IllegalCharacter(5)), result)
    }

    @Test
    fun toStringIsTheRawValue() {
        assertEquals("abc", SessionId.parse("abc").getOrNull().toString())
    }
}
