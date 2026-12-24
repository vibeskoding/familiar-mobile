package com.vibeskoding.familiar.core.computer

/** The rows of the check-up, in the order they run (US-011.1). */
public enum class CheckStep { Reachable, SignIn, Shell, Command, Version, Sessions, Cards, Permission }

/** What a passed or doubtful row has to tell beyond its word. */
public sealed interface CheckNote {
    public data object None : CheckNote

    /** The shell or the command that was found. */
    public data class Place(val path: String) : CheckNote

    /** The command, found only outside the search path of a plain command line. */
    public data class PlaceFound(val path: String) : CheckNote

    public data class Version(val verdict: VersionVerdict, val featuresOff: Set<VersionedFeature>) : CheckNote

    /** The default permission mode, `null` when the settings name none. */
    public data class Mode(val mode: String?, val rarelyAsks: Boolean) : CheckNote
}

/** Why a row failed. */
public sealed interface CheckProblem {
    public data class NotReached(val reach: Reach) : CheckProblem

    public data class Command(val finding: CommandFinding) : CheckProblem

    public data class TooOld(val version: CliVersion, val featuresOff: Set<VersionedFeature>) : CheckProblem

    public data class Sessions(val finding: SessionsFinding) : CheckProblem

    public data class Cards(val finding: CardsFinding) : CheckProblem
}

public sealed interface CheckState {
    public data object Waiting : CheckState

    /** An earlier row failed, so this one was not looked at. */
    public data object Skipped : CheckState

    public data class Passed(val note: CheckNote = CheckNote.None) : CheckState

    /** It works, and the person should know something about it. */
    public data class Warned(val note: CheckNote) : CheckState

    public data class Failed(val problem: CheckProblem) : CheckState
}

public data class CheckRow(val step: CheckStep, val state: CheckState)

/** The rows that [findings] show now. A row that depends on a failed one is skipped. O(1). */
public fun checkRows(findings: CheckFindings, range: TestedRange = SHIPPED_RANGE): List<CheckRow> = CheckStep.entries
    .filter { it != CheckStep.Cards || findings.withCards }
    .map { CheckRow(it, stateOf(it, findings, range)) }

/** Every row has its result. */
public val List<CheckRow>.isFinished: Boolean get() = none { it.state == CheckState.Waiting }

private fun stateOf(step: CheckStep, findings: CheckFindings, range: TestedRange): CheckState = when (step) {
    CheckStep.Reachable -> reachable(findings.reach)
    CheckStep.SignIn -> signIn(findings.reach)
    CheckStep.Shell -> onComputer(findings) { CheckState.Passed(CheckNote.Place(it.shell)) }
    CheckStep.Command -> onComputer(findings) { command(it.command) }
    CheckStep.Version -> withCommand(findings) { version(findings, it, range) }
    CheckStep.Sessions -> withCommand(findings) { sessions(findings.sessions) }
    CheckStep.Cards -> onComputer(findings) { cards(findings.cards) }
    CheckStep.Permission -> onComputer(findings) { permission(it.permission) }
}

private fun reachable(reach: Reach?): CheckState = when (reach) {
    null -> CheckState.Waiting
    Reach.NoNetwork, Reach.Unreachable -> CheckState.Failed(CheckProblem.NotReached(reach))
    Reach.Online, Reach.IdentityNotTrusted, Reach.SignInRefused, Reach.Incompatible -> CheckState.Passed()
}

private fun signIn(reach: Reach?): CheckState = when (reach) {
    null -> CheckState.Waiting

    Reach.Online -> CheckState.Passed()

    Reach.NoNetwork, Reach.Unreachable -> CheckState.Skipped

    Reach.IdentityNotTrusted, Reach.SignInRefused, Reach.Incompatible ->
        CheckState.Failed(CheckProblem.NotReached(reach))
}

private fun onComputer(findings: CheckFindings, state: (CliFindings) -> CheckState): CheckState = when {
    findings.reach != null && findings.reach != Reach.Online -> CheckState.Skipped
    else -> findings.computer?.let(state) ?: CheckState.Waiting
}

private fun withCommand(findings: CheckFindings, state: (CliFindings) -> CheckState): CheckState =
    onComputer(findings) { computer ->
        if (computer.command is CommandFinding.Found) state(computer) else CheckState.Skipped
    }

private fun command(finding: CommandFinding): CheckState = when (finding) {
    is CommandFinding.Found -> CheckState.Passed(
        if (finding.onPlainPath) CheckNote.Place(finding.path) else CheckNote.PlaceFound(finding.path),
    )

    CommandFinding.NotFound, is CommandFinding.ChosenNotRunnable, is CommandFinding.DoesNotRun ->
        CheckState.Failed(CheckProblem.Command(finding))
}

private fun version(findings: CheckFindings, computer: CliFindings, range: TestedRange): CheckState {
    val verdict = range.verdict(CliVersion.of(computer.versionText))
    val note = CheckNote.Version(verdict, findings.featuresOff)
    return when (verdict) {
        is VersionVerdict.BelowFloor ->
            CheckState.Failed(CheckProblem.TooOld(verdict.version, findings.featuresOff))

        is VersionVerdict.Tested ->
            if (findings.featuresOff.isEmpty()) CheckState.Passed(note) else CheckState.Warned(note)

        is VersionVerdict.Newer, VersionVerdict.Unknown -> CheckState.Warned(note)
    }
}

private fun sessions(finding: SessionsFinding?): CheckState = when (finding) {
    null -> CheckState.Waiting

    SessionsFinding.Works -> CheckState.Passed()

    is SessionsFinding.Off, is SessionsFinding.Fails, SessionsFinding.Unreadable, SessionsFinding.NoAnswer ->
        CheckState.Failed(CheckProblem.Sessions(finding))
}

private fun cards(finding: CardsFinding?): CheckState = when (finding) {
    null -> CheckState.Waiting

    CardsFinding.Watching -> CheckState.Passed()

    CardsFinding.Off, CardsFinding.Declined, CardsFinding.NeedsAttention, CardsFinding.NotChecked ->
        CheckState.Failed(CheckProblem.Cards(finding))
}

private fun permission(finding: PermissionFinding): CheckState {
    val note = CheckNote.Mode(finding.mode, finding.rarelyAsks)
    return if (finding.rarelyAsks) CheckState.Warned(note) else CheckState.Passed(note)
}
