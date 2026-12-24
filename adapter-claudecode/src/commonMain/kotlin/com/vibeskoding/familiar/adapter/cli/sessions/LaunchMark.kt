package com.vibeskoding.familiar.adapter.cli.sessions

/** First field of each line the launch scripts print. */
internal object LaunchMark {
    /** The folder of the session does not exist. */
    const val NO_FOLDER: String = "G"

    /** `T TAB seconds`: the computer's own time just before the launch (epoch). */
    const val TIME: String = "T"

    /** `X TAB exit code TAB output on one line` of the resume command. */
    const val EXIT: String = "X"

    /** `J TAB job record on one line`; the record is empty when it cannot be read. */
    const val RECORD: String = "J"

    /** `F TAB path`: where a folder really is, without links. */
    const val FOLDER: String = "F"

    /** The copy was removed. */
    const val REMOVED: String = "R"

    /** `S TAB files`: how many files the scratch folders of some jobs hold. */
    const val SCRATCH: String = "S"
}
