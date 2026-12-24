package com.vibeskoding.familiar.adapter.cli.sessions

/** First field of each line the feed prints. */
internal object FeedMark {
    /** `A TAB exit code TAB output on one line`: the agent list, when it changed. */
    const val AGENTS: String = "A"

    /** `P TAB process ids`: the listed processes an editor window started. */
    const val PANELS: String = "P"

    /** `C TAB job ids`: the jobs a client of another connection or terminal is attached to, when the set changed. */
    const val ATTACHED: String = "C"

    /** `N TAB conversation ids`: every saved conversation, when the set changed. */
    const val NAMES: String = "N"

    /** Facts of one changed conversation, see [FACTS_PROGRAM]. */
    const val SAVED: String = "S"

    /** The end of a round that printed something. */
    const val ROUND: String = "E"
}
