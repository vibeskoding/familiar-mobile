package com.vibeskoding.familiar.core.cache

/** What a transcript line is, for the clock. */
public enum class EntryKind {
    /** A line of type `assistant`. */
    Assistant,

    /** A `system` line with subtype `compact_boundary`: the conversation was compacted here. */
    CompactBoundary,

    /** Any other line. */
    Other,
}

/**
 * The part of one line of the main transcript that the prompt-cache clock reads. The line is untrusted host data: the
 * parser that builds an entry counts a field of the wrong type as absent, a token count as a non-negative integer or 0,
 * and a timestamp as valid only in the form [IsoUtc.parseMillis] accepts. A line without the `cache_creation` split
 * carries its aggregate as [write5mTokens]: a write of unknown lifetime counts as the shorter one.
 */
public data class TranscriptEntry(
    val kind: EntryKind,
    /** Epoch milliseconds of the line's timestamp, `null` when it is absent or not valid. */
    val timestampMs: Long? = null,
    /** The line belongs to a subagent conversation. */
    val isSidechain: Boolean = false,
    /** A failed turn: `isApiErrorMessage` is true or the model is `<synthetic>`. */
    val isFailedTurn: Boolean = false,
    val readTokens: Long = 0,
    val write5mTokens: Long = 0,
    val write1hTokens: Long = 0,
    /** The lifetime the request asked for (`promptCacheRequested`), `null` when absent or unknown. */
    val requestedTtl: CacheTtl? = null,
) {
    /** True when the line can set the clock: a main-transcript assistant line, not a failed turn, with a timestamp. */
    internal val qualifies: Boolean
        get() = kind == EntryKind.Assistant && !isSidechain && !isFailedTurn && timestampMs != null

    internal val cacheTokens: Long get() = readTokens + write5mTokens + write1hTokens

    /** The lifetime of the entry this line wrote (the shorter one when it wrote both), `null` for a read-only line. */
    internal fun writtenTtl(): CacheTtl? = when {
        write5mTokens > 0 -> CacheTtl.FiveMinutes
        write1hTokens > 0 -> CacheTtl.OneHour
        else -> null
    }
}
