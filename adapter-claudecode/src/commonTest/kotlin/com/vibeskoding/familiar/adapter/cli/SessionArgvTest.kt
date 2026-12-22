package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionArgvTest {
    private val id = "0b3f1c52-8d4e-4a67-9c21-5e7a1d9f3b48"

    private fun ok(vararg args: String): Outcome<List<String>, ArgvError> = Outcome.Success(args.toList())

    private fun args(vararg args: String): List<String> = args.toList()

    private fun failure(error: ArgvError): Outcome<List<String>, ArgvError> = Outcome.Failure(error)

    @Test
    fun newSessionPutsTheNameBeforeAndThePromptAfterTheSeparator() {
        assertEquals(args("--bg", "--name=n", "--", "-x"), newSessionArgs("-x", " n "))
        assertEquals(
            args("--bg", "--", "--dangerously-skip-permissions"),
            newSessionArgs("--dangerously-skip-permissions"),
        )
    }

    @Test
    fun newSessionKeepsAnEmptyPromptAndPassesItVerbatim() {
        assertEquals(args("--bg", "--", ""), newSessionArgs(""))
        assertEquals(args("--bg", "--", "line1\nline2  x"), newSessionArgs("line1\nline2  x"))
    }

    @Test
    fun newSessionOmitsABlankNameAndCleansTheOthers() {
        assertEquals(args("--bg", "--", "p"), newSessionArgs("p", "   "))
        assertEquals(args("--bg", "--", "p"), newSessionArgs("p", null))
        assertEquals(args("--bg", "--name=a bc", "--", "p"), newSessionArgs("p", "a\nb\u202ec"))
        assertEquals(args("--bg", "--name=a-b", "--", "p"), newSessionArgs("p", "a-b"))
    }

    @Test
    fun theNameIsOneArgumentWhateverItHolds() {
        assertEquals(
            args("--bg", "--name=--dangerously-skip-permissions", "--", "p"),
            newSessionArgs("p", "--dangerously-skip-permissions"),
        )
        assertEquals(args("--bg", "--name=-p", "--", "p"), newSessionArgs("p", "  -p"))
        assertEquals(args("--bg", "--name=-p", "--", "p"), newSessionArgs("p", "\u200b-p"))
        assertEquals(args("--bg", "--name=a=b=c", "--", "p"), newSessionArgs("p", "a=b=c"))
        assertEquals(args("--bg", "--name==x", "--", "p"), newSessionArgs("p", "=x"))
    }

    @Test
    fun aLongNameIsPassedInFull() {
        val name = "x".repeat(300)
        assertEquals(args("--bg", "--name=$name", "--", "p"), newSessionArgs("p", name))
        assertEquals(
            ok("--resume", id, "--bg", "--name=$name"),
            moveToBackgroundArgs(SessionRow(sessionId = id, name = name)),
        )
        assertEquals(ok("--resume", id, "--bg", "--", "/rename $name"), renameArgs(id, name))
    }

    @Test
    fun moveToBackgroundResumesUnderTheSameId() {
        val row = SessionRow(sessionId = id)
        assertEquals(ok("--resume", id, "--bg"), moveToBackgroundArgs(row))
        assertEquals(ok("--resume", id, "--bg"), moveToBackgroundArgs(row, ""))
        assertEquals(ok("--resume", id, "--bg", "--", "go"), moveToBackgroundArgs(row, "go"))
        assertEquals(
            ok("--resume", id, "--bg", "--name=n", "--", "go"),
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
            ok("--resume", id, "--bg", "--name=-x"),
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
    }

    @Test
    fun renameRefusesAnEmptyNameAfterTheIdCheck() {
        for (blank in listOf(null, "", "  ", "\n\t", "\u202E\u200B")) {
            assertEquals(failure(ArgvError.EmptyName), renameArgs(id, blank), "name=$blank")
        }
        assertEquals(failure(ArgvError.InvalidSessionId), renameArgs("u", ""))
    }

    @Test
    fun renameRefusesAnInvalidId() {
        for (bad in listOf(null, "", "u", "-p", "../x", "$id --x")) {
            assertEquals(failure(ArgvError.InvalidSessionId), renameArgs(bad, "n"), "id=$bad")
        }
    }
}
