package com.vibeskoding.familiar.core.driver

/**
 * How much a session does without asking, in the order the computer's program cycles through. [key] is the stable wire
 * name; [looseness] grows with what runs unasked.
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

/**
 * The first mode a switch from [current] to [target] passes that lets more run than both of them, or null. The
 * program has one key for this and it cycles, so a confirmation can name what the person did not ask for.
 * [SessionMode.Bypass] counts as passed although a session may not offer it. O(modes).
 */
public fun looserModeOnTheWay(current: SessionMode, target: SessionMode): SessionMode? {
    val modes = SessionMode.entries
    val limit = maxOf(current.looseness, target.looseness)
    return generateSequence(following(current)) { following(it) }
        .take(modes.size - 1)
        .takeWhile { it != target }
        .firstOrNull { it.looseness > limit }
}

private fun following(mode: SessionMode): SessionMode =
    SessionMode.entries.let { modes -> modes[(mode.ordinal + 1) % modes.size] }
