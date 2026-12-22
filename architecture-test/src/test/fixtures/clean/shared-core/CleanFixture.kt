package com.vibeskoding.familiar.core.fixture

import com.vibeskoding.familiar.core.fsm.FsmState
import kotlin.jvm.JvmInline

// The host sends a reply (see the contract); nothing here is code.
// if the host closes the channel, stop reading

/** Sealed state root: allowed. */
public sealed interface DoorState : FsmState

/** Sealed error root: allowed. */
public sealed interface DoorError {
    public data object Jammed : DoorError
}

@JvmInline
public value class DoorId(public val value: String)

// reason: the constant is a protocol number from the contract, not a tunable.
@Suppress("MagicNumber")
public const val PROTOCOL_VERSION: Int = 7

@Suppress("MagicNumber") // reason: the constant is a protocol number from the contract.
public const val OTHER_PROTOCOL_VERSION: Int = 8

/** A label without any vendor name. */
public const val CLEAN_LABEL: String = "Works with your agent"

public object Constants {
    public const val LIMIT: Int = 3
}
