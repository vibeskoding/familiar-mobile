package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.agents.FACTS_MARK
import com.vibeskoding.familiar.adapter.cli.agents.ROUND_MARK
import com.vibeskoding.familiar.adapter.cli.backgroundRefusalIn
import com.vibeskoding.familiar.adapter.cli.listedRows
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.session.SessionReading
import com.vibeskoding.familiar.host.transport.ScriptOutput

/**
 * Folds the lines of the feed into the session list of one computer. It starts from the rows of an earlier reading, so
 * a new connection brings only what changed in between. Not thread-safe: one collector owns it. Space O(sessions).
 */
internal class SessionLedger(known: List<SessionRow>) {
    private val saved: MutableMap<String, SavedFacts> =
        known.mapNotNull(SavedFacts::of).associateByTo(mutableMapOf()) { it.sessionId }
    private var panels: Set<Long> = emptySet()
    private var attached: Set<String> = emptySet()
    private var listed: Outcome<List<SessionRow>, SessionListError> = Outcome.Success(emptyList())
    private var backgroundOff: BackgroundOff? = null
    private val agents = AgentRoster()

    /** Takes one [line]; the result is a new reading, or `null` when the line completes none. O(line), or O(rows). */
    fun take(line: String): Outcome<SessionReading, SessionListError>? {
        val fields = line.split('\t')
        val mark = fields.first()
        if (mark == FACTS_MARK || mark == ROUND_MARK) agents.take(line) else store(mark, fields.drop(1))
        return when (mark) {
            FeedMark.AGENTS -> reading(isComplete = false)
            FeedMark.ROUND -> reading(isComplete = true)
            else -> null
        }
    }

    private fun store(mark: String, rest: List<String>) {
        when (mark) {
            FeedMark.PANELS -> panels = wordsOf(rest).mapNotNull(String::toLongOrNull).toSet()
            FeedMark.ATTACHED -> attached = wordsOf(rest)
            FeedMark.NAMES -> saved.keys.retainAll(wordsOf(rest))
            FeedMark.SAVED -> SavedFacts.parse(rest)?.let { saved[it.sessionId] = it.completedBy(saved[it.sessionId]) }
            FeedMark.AGENTS -> listedFrom(rest)
        }
    }

    private fun wordsOf(rest: List<String>): Set<String> = rest.firstOrNull().orEmpty().split(' ').toSet()

    private fun listedFrom(rest: List<String>) {
        val code = rest.firstOrNull()?.toIntOrNull()
        val text = rest.getOrNull(1)
        backgroundOff = if (code == null || code == 0) null else backgroundRefusalIn(text.orEmpty())
        listed = when {
            // Nothing can run in the background there, which is no failure: the saved conversations are the list.
            backgroundOff != null -> Outcome.Success(emptyList())

            code == null || text == null -> Outcome.Failure(SessionListError.UnexpectedOutput)

            else -> listedRows(ScriptOutput(code, text, stderr = ""))
        }
    }

    private fun reading(isComplete: Boolean): Outcome<SessionReading, SessionListError> = when (val now = listed) {
        is Outcome.Failure -> now

        is Outcome.Success -> {
            val jobs = now.value.map { it.copy(attachedElsewhere = it.id in attached) }
            val rows = agents.counted(mergedRows(jobs, saved, panels))
            Outcome.Success(SessionReading(rows, isComplete, backgroundOff))
        }
    }
}
