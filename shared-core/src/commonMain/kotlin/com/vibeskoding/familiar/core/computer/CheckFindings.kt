package com.vibeskoding.familiar.core.computer

/** How far the connection to the computer got. */
public enum class Reach { Online, NoNetwork, Unreachable, IdentityNotTrusted, SignInRefused, Incompatible }

/** What was found where the command should be. */
public sealed interface CommandFinding {
    /** It runs without a login shell from [path]. [onPlainPath]: a plain command line finds it by itself. */
    public data class Found(val path: String, val onPlainPath: Boolean) : CommandFinding

    public data object NotFound : CommandFinding

    /** The path the person typed is no program the computer can run (US-011.4). */
    public data class ChosenNotRunnable(val path: String) : CommandFinding

    /** It is there, but `--version` failed in the environment the phone uses (DEC-126). */
    public data class DoesNotRun(val path: String) : CommandFinding
}

/**
 * The default permission mode of the user's own settings, [mode] as written there, and whether a rule allows every
 * shell command. Nothing else of the settings file leaves the computer (US-013.1b).
 */
public data class PermissionFinding(val mode: String?, val allowsEveryCommand: Boolean) {
    /** Few requests will reach the phone (US-011.9). */
    public val rarelyAsks: Boolean get() = allowsEveryCommand || mode == BYPASS

    private companion object {
        const val BYPASS = "bypassPermissions"
    }
}

/** What one script found on the computer. Every text is untrusted. */
public data class CliFindings(
    val shell: String,
    val command: CommandFinding,
    val versionText: String,
    val permission: PermissionFinding,
)

/** Why the computer refuses background sessions (US-228.1). */
public enum class BackgroundReason { Setting, Environment, TooOld, NotEnabled }

/** What the command for the list of sessions did. */
public sealed interface SessionsFinding {
    public data object Works : SessionsFinding

    public data class Off(val reason: BackgroundReason) : SessionsFinding

    /** It failed; [message] is the start of what it wrote, with invisible characters removed (US-011.5). */
    public data class Fails(val message: String) : SessionsFinding

    /** It succeeded, but what it printed is no list of sessions. */
    public data object Unreadable : SessionsFinding

    /** No answer: the connection broke or the time was up. */
    public data object NoAnswer : SessionsFinding
}

/** Whether approval cards of the computer can reach this phone. */
public enum class CardsFinding { Watching, Off, Declined, NeedsAttention, NotChecked }

/** A thing the app does by typing into the program, which it offers only for versions it has seen (US-012.5). */
public enum class VersionedFeature { ModeSwitch, Rewind, Fork, StopAgent, StopTask, SendToBackground, TakeBack, Trust }

/**
 * Everything a check-up has found so far; `null` is not found out yet. [featuresOff] belongs to the version of
 * [computer]. [withCards] says that this app can look for the cards at all.
 */
public data class CheckFindings(
    val reach: Reach? = null,
    val computer: CliFindings? = null,
    val featuresOff: Set<VersionedFeature> = emptySet(),
    val sessions: SessionsFinding? = null,
    val cards: CardsFinding? = null,
    val withCards: Boolean = false,
)
