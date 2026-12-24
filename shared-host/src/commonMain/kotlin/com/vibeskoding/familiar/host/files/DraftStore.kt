package com.vibeskoding.familiar.host.files

/** The file [path] on one computer. */
public data class DraftKey(val computerId: Long, val path: String)

/** Unsaved [text] of a file whose content had the digest [baseSha256] when the person began to edit. */
public data class Draft(val text: String, val baseSha256: String, val savedAtMillis: Long)

/**
 * Unsaved edits, only in the private storage of the app (US-084). It refuses a path with a secret name, so that no part
 * of a secret is ever on the phone.
 */
public interface DraftStore {
    public suspend fun find(key: DraftKey): Draft?

    /** Keeps [draft] in place of an older one. */
    public suspend fun keep(key: DraftKey, draft: Draft)

    public suspend fun drop(key: DraftKey)

    /** Deletes every draft of a computer that is removed from the phone, and takes no new one for it. */
    public suspend fun dropAll(computerId: Long)

    /** Deletes what belongs to no computer of [computerIds], and what an interrupted write left behind. */
    public suspend fun keepOnly(computerIds: Set<Long>)
}
