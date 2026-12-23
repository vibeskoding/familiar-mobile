package com.vibeskoding.familiar.core.digest

import com.vibeskoding.familiar.core.text.isJsSpace
import com.vibeskoding.familiar.core.text.skipJsSpace

private const val MIN_UNDO_PROMPT = 6
private const val MAX_SAFE_DIGITS = 16
private const val MAX_SAFE_INTEGER = 9_007_199_254_740_991L
private const val DIGEST_LIST_TAG = "text"

/**
 * The prompt that settled a revision: [text] is what follows the id (or the whole undo prompt); [own] says this client
 * sent it.
 */
internal class Answer(val own: Boolean, val text: String)

/** One version of one item: the item as one reply wrote it and what became of it. */
internal class Revision(val item: DigestItem, val msg: String) {
    var superseded = false
    var answer: Answer? = null

    val isOpen: Boolean get() = answer == null && !superseded

    val state: DigestState
        get() {
            val answer = answer
            return when {
                answer != null -> if (item is DigestDecision) {
                    DigestState.Undone
                } else if (answer.own) {
                    DigestState.Answered
                } else {
                    DigestState.Elsewhere
                }

                superseded -> DigestState.Superseded

                else -> DigestState.Open
            }
        }
}

/** The open revision that a prompt would answer, and the text it carries. */
internal class PromptMatch(val rev: Revision, val shown: String)

/**
 * The number of an undo prompt at [from]: `undo` in any case, white space, an optional `#`, digits; 0 when it is not
 * one or the number is not a safe integer of at least 1.
 */
internal fun undoNumber(text: String, from: Int): Long {
    val verbEnd = from + UNDO_VERB.length
    val isUndo =
        text.length - from >= MIN_UNDO_PROMPT && matchesAsciiIgnoreCase(text, from, UNDO_VERB) &&
            text[verbEnd].isJsSpace()
    val start = text.skipJsSpace(verbEnd).let { if (text.getOrNull(it) == '#') it + 1 else it }
    var end = start
    while (end < text.length && text[end] in '0'..'9') end++
    return if (isUndo && end > start) safeNumber(text.substring(start, end)) else 0L
}

private fun safeNumber(digits: String): Long {
    val significant = digits.trimStart('0')
    val number = if (significant.length > MAX_SAFE_DIGITS) 0L else significant.ifEmpty { "0" }.toLong()
    return if (number in 1..MAX_SAFE_INTEGER) number else 0L
}

/**
 * The digest of a whole session: the items of every reply and the state of each, derived from the transcript alone, so
 * the same transcript gives the same digest after a reload, in another window and on the phone. Fed in transcript
 * order, once
 * per message. States of one revision: open, answered, elsewhere, undone, superseded (a later reply carries the same
 * key
 * while this one was still open); a revision that was answered stays answered when the key is asked again later.
 *
 * Complexity (a reply of n characters, m items in it, a prompt of length L, a longest open id of length D):
 * [addReply] O(n + m); [addPrompt] O(min(L, D)) by walking a trie of the open ids over the start of the prompt, plus
 * O(1)
 * per decision lookup; no pattern runs over the prompt past its first digits; [rows] O(items); space O(items + ids +
 * the text
 * of the prompts that answered an item). Nothing is cut: an answer is the whole remainder of the prompt.
 */
internal class DigestIndex {
    /** Replies that carry items, oldest first. */
    private val messages = ArrayList<List<Revision>>()
    private val latest = HashMap<String, Revision>()
    private val open = LinkedHashSet<Revision>()

    /** key -> the revision that a send made for an older one was refused as an answer to. */
    private val stale = HashMap<String, Revision>()
    private val ids = IdTrie()

    /**
     * Adds a reply: its items become the latest revisions of their keys; one still open is superseded, one answered
     * stays answered.
     */
    fun addReply(id: String, text: String?) {
        val items = readDigestMessage(text).items
        if (items.isEmpty()) return
        messages.add(
            items.map { item ->
                val rev = Revision(item, id)
                latest.put(item.key, rev)?.let { before ->
                    if (before.answer == null) before.superseded = true
                    open.remove(before)
                }
                open.add(rev)
                if (item is DigestQuestion) ids.insert(item.id)
                rev
            },
        )
    }

    /**
     * The open latest revision that [text] would answer: a question by `{id}:` at the start of the prompt (the longest
     * id wins),
     * a decision by `undo #{n}`. `null` for anything else, for a prompt that is not text, and when nothing is open.
     */
    fun match(text: String?): PromptMatch? {
        if (open.isEmpty() || text == null) return null
        val from = text.skipJsSpace()
        val hit = ids.match(text, from)
        val question = hit?.let { latest["q:${it.id}"] }?.takeIf(Revision::isOpen)
        val number = undoNumber(text, from)
        val decision = if (number > 0) latest["d:$number"]?.takeIf(Revision::isOpen) else null
        return when {
            hit != null && question != null -> PromptMatch(
                question,
                text.substring(hit.after).dropWhile { it == ' ' || it == '\t' },
            )

            decision != null -> PromptMatch(decision, text.substring(from))

            else -> null
        }
    }

    /**
     * A user prompt: [own] says this client sent it, and [sentMsg] gives, for an item this client sent an answer for
     * that is
     * still on its way, the id of the reply whose revision the user clicked. A send queued while the agent worked can
     * land after
     * the item changed: the prompt does not answer the newer revision, and that revision is marked stale. Returns the
     * revision
     * it answered, or `null`.
     */
    fun addPrompt(text: String?, own: Boolean, sentMsg: (String) -> String?): Revision? {
        val (rev, shown) = match(text)?.let { it.rev to it.shown } ?: return null
        val sent = sentMsg(rev.item.key)
        return if (sent != null && sent != rev.msg) {
            stale[rev.item.key] = rev
            null
        } else {
            rev.answer = Answer(own, shown)
            open.remove(rev)
            (rev.item as? DigestQuestion)?.let { ids.remove(it.id) }
            rev
        }
    }

    /** True when [rev] was refused as the answer to a click made for an older revision (its row says it changed). */
    fun isStale(rev: Revision): Boolean = stale[rev.item.key] === rev

    fun counts(isSeen: (key: String, msg: String) -> Boolean): DigestCounts {
        val waiting = open.count { it.item is DigestQuestion }
        val decided = open.count { it.item is DigestDecision && !isSeen(it.item.key, it.msg) }
        return DigestCounts(waiting, decided)
    }

    /** Every row, newest reply first, the items of one reply in the order of their block. O(items). */
    fun rows(isSeen: (key: String, msg: String) -> Boolean): List<DigestRow> =
        messages.asReversed().flatMap { revisions -> revisions.map { rowOf(it, isSeen) } }

    private fun rowOf(rev: Revision, isSeen: (String, String) -> Boolean): DigestRow {
        val item = rev.item
        val state = if (rev.state == DigestState.Open && item is DigestDecision &&
            isSeen(item.key, rev.msg)
        ) {
            DigestState.Seen
        } else {
            rev.state
        }
        val section = when {
            state != DigestState.Open -> DigestSection.Earlier
            item is DigestQuestion -> DigestSection.Waiting
            else -> DigestSection.Decided
        }
        val tag = if (item is DigestDecision && item.fromList) DIGEST_LIST_TAG else null
        return DigestRow(
            key = item.key,
            section = section,
            state = state,
            msg = rev.msg,
            text = item.text,
            answer = rev.answer?.text,
            stale = state == DigestState.Open && isStale(rev),
            tag = tag,
            body = bodyOf(item),
        )
    }

    private fun bodyOf(item: DigestItem): RowBody = when (item) {
        is DigestQuestion -> RowBody.Question(
            item.options.mapIndexed { index, option ->
                RowOption(
                    option.label,
                    option.safe,
                    option.recommended,
                    answerText(item, index),
                    needsComposer(option.label),
                )
            },
        )

        is DigestDecision -> RowBody.Decision(undoText(item))
    }
}
