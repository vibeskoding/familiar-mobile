package com.vibeskoding.familiar.host.composer

import com.vibeskoding.familiar.core.compose.MentionEntry
import com.vibeskoding.familiar.host.agent.HostError

/** What is known of the files a session's folder holds. */
public sealed interface MentionListing {
    /** [entries] so far; [complete] once the computer has named them all. */
    public data class Found(val entries: List<MentionEntry>, val complete: Boolean) : MentionListing

    public data class Failed(val cause: HostError) : MentionListing
}
