package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.core.driver.SessionMode

/** Why the mode was not read or not switched. */
internal enum class ModeTrouble {
    NotRunning,
    NotAtPrompt,
    TurnRuns,
    HeldElsewhere,
    NotOffered,
    UnknownScreen,
    Uncertain,
    HostFailed,
}

/** Where the person is in switching the mode (pattern: finite state machine). */
internal sealed interface ModeStep {
    data object Closed : ModeStep

    /** The mode is being read from the session's screen. */
    data object Reading : ModeStep

    /** The session is in [current]; the person picks another one. */
    data class Choosing(val current: SessionMode) : ModeStep

    /**
     * The person must agree before the session goes to [target]. [passed] is a looser mode it goes through on the way,
     * or null when the question is about the target itself.
     */
    data class Confirming(val target: SessionMode, val passed: SessionMode?) : ModeStep

    data class Switching(val target: SessionMode) : ModeStep

    data class Failed(val trouble: ModeTrouble) : ModeStep
}

/** The mode of a session: [known] as it was last read, or null when it may be another now, and the open [step]. */
internal data class ModeState(val known: SessionMode? = null, val step: ModeStep = ModeStep.Closed)
