package com.vibeskoding.familiar.core.settings

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** How long the connections stay open while the app is in the background (US-078.1). [key] is the stored value. */
public enum class BackgroundConnection(public val key: String) {
    /** While a session works, and [LINGER] after the last one finished: the default. */
    WhileWorking("while_working"),

    /** Until the person ends it. */
    Always("always"),

    /** Never: the connections close when the app leaves the screen. */
    OnlyWhileOpen("only_while_open"),
    ;

    public companion object {
        /** How long [WhileWorking] keeps the connections after the last session finished. */
        public val LINGER: Duration = 10.minutes

        /** The choice stored as [key]; an unknown value is the default, so a damaged store never costs battery. */
        public fun of(key: String): BackgroundConnection = entries.firstOrNull { it.key == key } ?: WhileWorking
    }
}
