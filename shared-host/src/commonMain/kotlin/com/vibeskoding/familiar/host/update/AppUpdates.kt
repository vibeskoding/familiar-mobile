package com.vibeskoding.familiar.host.update

import com.vibeskoding.familiar.core.update.BlockedVersion
import com.vibeskoding.familiar.core.update.UpdateState
import kotlinx.coroutines.flow.StateFlow

/** Checks, downloads and installs a new version of the app. */
public interface AppUpdates {
    public val state: StateFlow<UpdateState>

    /** The entry about the running version when it is known to be bad (US-077). */
    public val warning: StateFlow<BlockedVersion?>

    /** Reads the manifests, and downloads a new version when the network allows it. No request while checks are off. */
    public suspend fun check()

    /** The person asked for the download now, on any network. */
    public suspend fun download()

    /** The person asked for the install. It does nothing unless a verified file is here. */
    public suspend fun install()
}
