package com.vibeskoding.familiar.core.computer

import com.vibeskoding.familiar.core.fsm.FsmState

/** Where the person is in "Set up Familiar" (US-010.1). The identity comes before the key: DEC-09. */
public sealed interface SetupStep : FsmState {
    /** Its place in the row of steps, from 1. */
    public val position: Int

    /** What is needed. */
    public data object Hello : SetupStep {
        override val position: Int get() = 1
    }

    /** The form for the first computer. */
    public data object AddComputer : SetupStep {
        override val position: Int get() = 2
    }

    /** Reaches the computer, and lets the person compare its identity. */
    public data class Identity(val computerId: Long) : SetupStep {
        override val position: Int get() = 3
    }

    /** The computer has to allow this phone. */
    public data class Key(val computerId: Long) : SetupStep {
        override val position: Int get() = 4
    }

    /** Looks whether the computer has what a session needs (US-011). The person goes on when they have read it. */
    public data class CheckUp(val computerId: Long) : SetupStep {
        override val position: Int get() = 5
    }

    public data class Done(val computerId: Long) : SetupStep {
        override val position: Int get() = COUNT
    }

    public companion object {
        public const val COUNT: Int = 6
    }
}

/** How far the computer lets this phone in; what is not known yet is no event. */
public enum class SetupContact { AsksIdentity, NeedsKey, Connected }

/** What moves the wizard. */
public sealed interface SetupEvent {
    /** The person read what is needed. */
    public data object Start : SetupEvent

    /** A computer was saved, or one was there already when the wizard began. */
    public data class Saved(val computerId: Long) : SetupEvent

    public data class Reached(val contact: SetupContact) : SetupEvent

    /** The person has read the check-up and goes on, whether every row passed or not. */
    public data object Checked : SetupEvent

    public data object Back : SetupEvent
}

/** The step after [event]; an event that has no meaning in a step changes nothing. O(1). */
public fun SetupStep.after(event: SetupEvent): SetupStep = when (this) {
    SetupStep.Hello -> when (event) {
        SetupEvent.Start -> SetupStep.AddComputer
        is SetupEvent.Saved -> SetupStep.Identity(event.computerId)
        is SetupEvent.Reached, SetupEvent.Checked, SetupEvent.Back -> this
    }

    SetupStep.AddComputer -> when (event) {
        is SetupEvent.Saved -> SetupStep.Identity(event.computerId)
        SetupEvent.Back -> SetupStep.Hello
        SetupEvent.Start, is SetupEvent.Reached, SetupEvent.Checked -> this
    }

    is SetupStep.Identity -> onTheWay(computerId, event)

    is SetupStep.Key -> onTheWay(computerId, event)

    is SetupStep.CheckUp -> if (event == SetupEvent.Checked) SetupStep.Done(computerId) else this

    is SetupStep.Done -> this
}

private fun SetupStep.onTheWay(computerId: Long, event: SetupEvent): SetupStep = when (event) {
    is SetupEvent.Reached -> when (event.contact) {
        SetupContact.AsksIdentity -> SetupStep.Identity(computerId)
        SetupContact.NeedsKey -> SetupStep.Key(computerId)
        SetupContact.Connected -> SetupStep.CheckUp(computerId)
    }

    SetupEvent.Back -> SetupStep.AddComputer

    SetupEvent.Start, is SetupEvent.Saved, SetupEvent.Checked -> this
}
