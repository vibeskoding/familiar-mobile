package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.host.connection.HostLink

/** Asks a computer once whether it has background sessions (US-228.1); the agent adapter implements it. */
public fun interface BackgroundCheck {
    /** Null when they work, else why they are off. A failure says that the command could not be asked. */
    public suspend fun check(link: HostLink): Outcome<BackgroundOff?, SessionListError>
}
