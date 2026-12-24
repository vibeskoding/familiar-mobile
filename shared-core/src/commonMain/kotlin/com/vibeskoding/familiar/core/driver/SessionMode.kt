package com.vibeskoding.familiar.core.driver

/**
 * How much a session does without asking, in the order a menu lists the modes. That is not the order in which the
 * computer's program steps through them: see [ModeCycle]. [key] is the stable wire name; [looseness] grows with what
 * runs unasked.
 */
public enum class SessionMode(public val key: String, internal val looseness: Int) {
    AskFirst(key = "default", looseness = 1),
    EditFreely(key = "acceptEdits", looseness = 2),
    PlanOnly(key = "plan", looseness = 0),
    Auto(key = "auto", looseness = 3),
    Bypass(key = "bypassPermissions", looseness = 4),
    ;

    public companion object {
        /** The mode with the wire name [key], or null for a name this version does not know. */
        public fun ofKey(key: String): SessionMode? = entries.firstOrNull { it.key == key }
    }
}
