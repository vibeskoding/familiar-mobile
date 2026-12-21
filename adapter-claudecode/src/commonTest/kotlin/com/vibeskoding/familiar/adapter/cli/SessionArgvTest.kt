package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionArgvTest {
    private val id = "0b3f1c52-8d4e-4a67-9c21-5e7a1d9f3b48"

    private fun ok(vararg args: String): Outcome<List<String>, ArgvError> = Outcome.Success(args.toList())

    private fun failure(error: ArgvError): Outcome<List<String>, ArgvError> = Outcome.Failure(error)

    @Test
    fun aSessionUuidIsCanonicalInEitherCase() {
        assertTrue(isSessionUuid(id))
        assertTrue(isSessionUuid(id.uppercase()))
    }

    @Test
    fun aSessionUuidRejectsEveryOtherShape() {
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
    fun newSessionPutsTheNameBeforeAndThePromptAfterTheSeparator() {
        assertEquals(ok("--bg", "--name", "n", "--", "-x"), newSessionArgs("-x", " n "))
        assertEquals(
            ok("--bg", "--", "--dangerously-skip-permissions"),
            newSessionArgs("--dangerously-skip-permissions"),
        )
    }

    @Test
    fun newSessionKeepsAnEmptyPromptAndPassesItVerbatim() {
        assertEquals(ok("--bg", "--", ""), newSessionArgs(""))
        assertEquals(ok("--bg", "--", "line1\nline2  x"), newSessionArgs("line1\nline2  x"))
    }

    @Test
    fun newSessionOmitsABlankNameAndCleansTheOthers() {
        assertEquals(ok("--bg", "--", "p"), newSessionArgs("p", "   "))
        assertEquals(ok("--bg", "--", "p"), newSessionArgs("p", null))
        assertEquals(ok("--bg", "--name", "a bc", "--", "p"), newSessionArgs("p", "a\nb\u202ec"))
        assertEquals(ok("--bg", "--name", "a-b", "--", "p"), newSessionArgs("p", "a-b"))
    }

    @Test
    fun newSessionRefusesANameThatStartsWithADashEvenAfterCleaning() {
        assertEquals(failure(ArgvError.NameStartsWithDash), newSessionArgs("p", "--dangerously-skip-permissions"))
        assertEquals(failure(ArgvError.NameStartsWithDash), newSessionArgs("p", "  -p"))
        assertEquals(failure(ArgvError.NameStartsWithDash), newSessionArgs("p", "\u200b-p"))
    }

    @Test
    fun moveToBackgroundResumesUnderTheSameId() {
        val row = SessionRow(sessionId = id)
        assertEquals(ok("--resume", id, "--bg"), moveToBackgroundArgs(row))
        assertEquals(ok("--resume", id, "--bg"), moveToBackgroundArgs(row, ""))
        assertEquals(ok("--resume", id, "--bg", "--", "go"), moveToBackgroundArgs(row, "go"))
        assertEquals(
            ok("--resume", id, "--bg", "--name", "n", "--", "go"),
            moveToBackgroundArgs(row.copy(name = " n "), "go"),
        )
        assertEquals(
            ok("--resume", id.uppercase(), "--bg"),
            moveToBackgroundArgs(SessionRow(sessionId = id.uppercase())),
        )
    }

    @Test
    fun moveToBackgroundChecksTheIdBeforeTheName() {
        assertEquals(
            failure(ArgvError.InvalidSessionId),
            moveToBackgroundArgs(SessionRow(sessionId = "u", name = "-x")),
        )
        assertEquals(failure(ArgvError.InvalidSessionId), moveToBackgroundArgs(SessionRow()))
        assertEquals(
            failure(ArgvError.NameStartsWithDash),
            moveToBackgroundArgs(SessionRow(sessionId = id, name = "-x")),
        )
    }

    @Test
    fun renameSendsTheCleanedNameAfterTheSeparator() {
        assertEquals(
            ok("--resume", id, "--bg", "--", "/rename acme/billing: ap"),
            renameArgs(id, "  acme/billing:\n ap "),
        )
        assertEquals(
            ok("--resume", id, "--bg", "--", "/rename --dangerously-skip-permissions"),
            renameArgs(id, "--dangerously-skip-permissions"),
        )
        val unicode = "日本語 \uD83D\uDE00"
        assertEquals(ok("--resume", id, "--bg", "--", "/rename $unicode"), renameArgs(id, unicode))
        assertEquals(ok("--resume", id, "--bg", "--", "/rename "), renameArgs(id, null))
    }

    @Test
    fun renameRefusesAnInvalidId() {
        for (bad in listOf(null, "", "u", "-p", "../x", "$id --x")) {
            assertEquals(failure(ArgvError.InvalidSessionId), renameArgs(bad, "n"), "id=$bad")
        }
    }
}
