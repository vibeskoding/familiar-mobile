package com.vibeskoding.familiar.adapter.cli.sessions

/** The first field of each line the trash scripts print. */
internal object TrashMark {
    /** `I TAB kind TAB files TAB bytes TAB path`: something of the session that is there. */
    const val ITEM: String = "I"

    /** `J TAB job id TAB its record on one line`, of a job whose record names the session somewhere. */
    const val RECORD: String = "J"

    /** `R TAB config folder`, by its real path. */
    const val ROOT: String = "R"

    /** `T TAB folder TAB manifest on one line`, empty when it cannot be read. */
    const val ENTRY: String = "T"

    /** A path leads outside the config folder; nothing was touched. */
    const val OUTSIDE: String = "O"

    /** A target of a restore exists, or the session has a conversation again; nothing moved. */
    const val IN_THE_WAY: String = "W"

    /** The trash folder or a file in it is missing; nothing moved. */
    const val MISSING: String = "M"

    /** `F TAB path TAB 1 or 0 TAB trash folder`: this file did not move; 1 when everything moved before it is back. */
    const val FAILED: String = "F"

    /** Everything moved. */
    const val MOVED: String = "K"
}
