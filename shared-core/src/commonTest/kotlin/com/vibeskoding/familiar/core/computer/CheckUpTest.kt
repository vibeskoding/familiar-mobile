package com.vibeskoding.familiar.core.computer

import com.vibeskoding.familiar.core.session.BackgroundOff
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private val COMPUTER = CliFindings(
    shell = "/bin/bash",
    command = CommandFinding.Found("/usr/bin/claude", onPlainPath = true),
    versionText = "2.1.357 (Claude Code)",
    permission = PermissionFinding("default", allowsEveryCommand = false),
)

private val ALL_WELL = CheckFindings(
    reach = Reach.Online,
    computer = COMPUTER,
    sessions = SessionsFinding.Works,
    cards = CardsFinding.Watching,
    withCards = true,
)

class CheckUpTest {
    private fun states(findings: CheckFindings) = checkRows(findings).associate { it.step to it.state }

    @Test
    fun everyRowPassesInOrder() {
        val rows = checkRows(ALL_WELL)
        assertEquals(CheckStep.entries.toList(), rows.map { it.step })
        assertTrue(rows.all { it.state is CheckState.Passed })
        assertTrue(rows.isFinished)
    }

    @Test
    fun aComputerThatDoesNotAnswerSkipsTheRest() {
        val rows = checkRows(CheckFindings(reach = Reach.Unreachable, withCards = true))
        assertEquals(CheckState.Failed(CheckProblem.NotReached(Reach.Unreachable)), rows.first().state)
        assertTrue(rows.drop(1).all { it.state == CheckState.Skipped })
        assertTrue(rows.isFinished)
    }

    @Test
    fun aRefusedKeyFailsTheSignInOfAComputerThatAnswers() {
        val states = states(CheckFindings(reach = Reach.SignInRefused))
        assertIs<CheckState.Passed>(states[CheckStep.Reachable])
        assertEquals(
            CheckState.Failed(CheckProblem.NotReached(Reach.SignInRefused)),
            states[CheckStep.SignIn],
        )
        assertEquals(CheckState.Skipped, states[CheckStep.Command])
    }

    @Test
    fun rowsWaitUntilTheyAreFoundOut() {
        val rows = checkRows(CheckFindings(reach = Reach.Online))
        assertEquals(CheckState.Waiting, rows.single { it.step == CheckStep.Command }.state)
        assertFalse(rows.isFinished)
    }

    @Test
    fun theCardsRowIsThereOnlyWhenTheyCanBeLookedFor() {
        assertFalse(checkRows(ALL_WELL.copy(withCards = false)).any { it.step == CheckStep.Cards })
    }

    @Test
    fun aMissingCommandSkipsWhatNeedsIt() {
        val findings = ALL_WELL.copy(computer = COMPUTER.copy(command = CommandFinding.NotFound))
        val states = states(findings)
        assertEquals(CheckState.Failed(CheckProblem.Command(CommandFinding.NotFound)), states[CheckStep.Command])
        assertEquals(CheckState.Skipped, states[CheckStep.Version])
        assertEquals(CheckState.Skipped, states[CheckStep.Sessions])
        assertIs<CheckState.Passed>(states[CheckStep.Permission])
    }

    @Test
    fun aCommandFoundOutsideThePlainPathSaysWhereItIs() {
        val found = CommandFinding.Found("/home/a/.local/bin/claude", onPlainPath = false)
        val states = states(ALL_WELL.copy(computer = COMPUTER.copy(command = found)))
        assertEquals(CheckState.Passed(CheckNote.PlaceFound(found.path)), states[CheckStep.Command])
    }

    @Test
    fun aVersionBelowTheFloorFailsAndANewerOrUnknownOneWarns() {
        fun version(text: String, off: Set<VersionedFeature> = emptySet()) =
            states(ALL_WELL.copy(computer = COMPUTER.copy(versionText = text), featuresOff = off))[CheckStep.Version]

        assertIs<CheckState.Failed>(version("2.1.100"))
        assertIs<CheckState.Warned>(version("2.2.0"))
        assertIs<CheckState.Warned>(version("no version"))
        assertIs<CheckState.Passed>(version("2.1.200"))
        assertEquals(
            CheckState.Warned(
                CheckNote.Version(VersionVerdict.Tested(CliVersion(2, 1, 200)), setOf(VersionedFeature.Rewind)),
            ),
            version("2.1.200", setOf(VersionedFeature.Rewind)),
        )
    }

    @Test
    fun sessionsThatAreOffFailWithTheirReason() {
        val off = SessionsFinding.Off(BackgroundOff.Setting)
        assertEquals(
            CheckState.Failed(CheckProblem.Sessions(off)),
            states(ALL_WELL.copy(sessions = off))[CheckStep.Sessions],
        )
    }

    @Test
    fun cardsThatAreNotWatchedFail() {
        assertEquals(
            CheckState.Failed(CheckProblem.Cards(CardsFinding.Off)),
            states(ALL_WELL.copy(cards = CardsFinding.Off))[CheckStep.Cards],
        )
    }

    @Test
    fun onlyBypassOrAnOpenShellRuleMeanFewRequests() {
        fun rarely(mode: String?, all: Boolean) = PermissionFinding(mode, all).rarelyAsks
        assertTrue(rarely("bypassPermissions", all = false))
        assertTrue(rarely("default", all = true))
        assertFalse(rarely("default", all = false))
        assertFalse(rarely("acceptEdits", all = false))
        assertFalse(rarely(null, all = false))
        val bypass = COMPUTER.copy(permission = PermissionFinding("bypassPermissions", false))
        assertIs<CheckState.Warned>(states(ALL_WELL.copy(computer = bypass))[CheckStep.Permission])
    }
}
