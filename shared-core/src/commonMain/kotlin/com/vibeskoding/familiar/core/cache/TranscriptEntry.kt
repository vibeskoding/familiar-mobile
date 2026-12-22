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
 * and a timestamp as valid only in the form [IsoUtc.parseMillis] accepts. A line whose `cache_creation` is absent, not
 * an object, or an empty object (the older shape) carries its aggregate as [write5mTokens]: a write of unknown lifetime
 * counts as the shorter one. A `cache_creation` object with any key, even an unknown one, is the split: the aggregate
 * is ignored and only the two known keys count, so the writes of a bucket the app does not know are not counted.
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
    /**
     * True for a real reply: a main-transcript assistant line that is not a failed turn. Its timestamp is not read
     * here.
     */
    internal val isReply: Boolean
        get() = kind == EntryKind.Assistant && !isSidechain && !isFailedTurn

    /** True when the line can set the countdown: a real reply with a timestamp. */
    internal val qualifies: Boolean
        get() = isReply && timestampMs != null

    internal val cacheTokens: Long get() = readTokens + write5mTokens + write1hTokens

    /** The lifetime of the entry this line wrote (the shorter one when it wrote both), `null` for a read-only line. */
    internal fun writtenTtl(): CacheTtl? = when {
        write5mTokens > 0 -> CacheTtl.FiveMinutes
        write1hTokens > 0 -> CacheTtl.OneHour
        else -> null
    }
}
