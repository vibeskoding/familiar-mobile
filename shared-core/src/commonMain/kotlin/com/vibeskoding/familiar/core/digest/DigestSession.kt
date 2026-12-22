package com.vibeskoding.familiar.core.digest

/**
 * The decision digest of one session, as the transcript and the local client state give it: feed it the replies and the
 * prompts in transcript order, tell it about the clicks of this client that are still on their way and the decisions
 * the
 * user marked Seen, and read the counts and the rows. The same transcript gives the same rows on every client; only
 * Seen and the clicks on their way are local.
 *
 * Not thread safe: use it from one coroutine or guard it. Complexity: see [DigestIndex]; `markSent` and `markSeen` are
 * O(1).
 */
public class DigestSession {
    private val index = DigestIndex()
    private val seen = HashSet<Pair<String, String>>()
    private val sent = HashMap<String, String>()

    /** An assistant reply [id] with its [text]; a reply that is not text (`null`) holds no digest. */
    public fun addReply(id: String, text: String?) {
        index.addReply(id, text)
    }

    /**
     * A user prompt. [own] is true when this client sent it by a click, false for the terminal or another client. A
     * click
     * recorded with [markSent] is forgotten once a prompt for its key matched an open revision, whether it answered it
     * or was
     * refused because the click was made for an older revision.
     */
    public fun addPrompt(text: String?, own: Boolean) {
        val hit = index.match(text)
        val answered = index.addPrompt(text, own) { sent[it] }
        if (hit != null && (answered != null || index.isStale(hit.rev))) sent.remove(hit.rev.item.key)
    }

    /** A click of this client on item [key] is on its way; [msg] is the reply whose revision the user clicked. */
    public fun markSent(key: String, msg: String) {
        sent[key] = msg
    }

    /** The decision [key] carried by reply [msg] was marked Seen on this client. */
    public fun markSeen(key: String, msg: String) {
        seen.add(key to msg)
    }

    public fun counts(): DigestCounts = index.counts(::isSeen)

    /** Every row, newest reply first, the items of one reply in the order of their block. */
    public fun rows(): List<DigestRow> = index.rows(::isSeen)

    private fun isSeen(key: String, msg: String): Boolean = (key to msg) in seen
}
