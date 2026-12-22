package com.vibeskoding.familiar.app

/** Release builds carry no debug guards; the debug source set holds the real implementation. */
internal object DebugGuards {
    @Suppress("UNUSED_PARAMETER") // reason: same signature as the debug source set, which uses the reaction.
    fun install(reaction: GuardReaction) = Unit
}
