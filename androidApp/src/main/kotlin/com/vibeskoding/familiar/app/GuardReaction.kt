package com.vibeskoding.familiar.app

/** What a debug guard does when it sees a violation. */
internal sealed interface GuardReaction {
    /** Write the violation to the log and keep running: what the app itself does. */
    data object Log : GuardReaction

    /** End the process at once, so a violation can never go unnoticed; only for tests of our own flows. */
    data object Crash : GuardReaction

    /** Hand the violation to [record]; used by tests that assert a violation was (or was not) seen. */
    class Record(val record: (Throwable) -> Unit) : GuardReaction
}
