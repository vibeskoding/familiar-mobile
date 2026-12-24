package com.vibeskoding.familiar.core.session

/**
 * Why a computer has no background sessions, as its own command says it (US-228.1). Saved conversations, search, files
 * and the terminal still work there.
 */
public enum class BackgroundOff {
    /** A setting on the computer turns them off. */
    Setting,

    /** A variable in the environment turns them off. */
    Environment,

    /** The command is older than background sessions. */
    TooOld,

    /** The command says that they are not enabled yet. */
    NotEnabled,
}
