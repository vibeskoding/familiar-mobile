package com.vibeskoding.familiar.core.report

private const val FIELD = '\t'
private const val LIST = ','
private const val FIELDS = 7

/**
 * The stored form of a [ProblemLog]: one line for each entry, with codes and numbers only, so nothing needs escaping.
 * Reading checks every field; a line with an unknown value is dropped, as after an update that removed a code.
 */
public object ProblemLogText {
    public fun write(log: ProblemLog): String = log.problems.joinToString("\n") { problem ->
        listOf(
            problem.code.key,
            problem.state?.key.orEmpty(),
            problem.error?.key.orEmpty(),
            problem.count.toString(),
            problem.firstAtMillis.toString(),
            problem.lastAtMillis.toString(),
            problem.actions.joinToString(LIST.toString()) { it.key },
        ).joinToString(FIELD.toString())
    }

    public fun read(text: String): ProblemLog = ProblemLog(
        text.lineSequence()
            .map { it.split(FIELD) }
            .filter { it.size == FIELDS }
            .mapNotNull(::problemOf)
            .toList()
            .takeLast(ProblemLog.MAX_PROBLEMS),
    )

    private fun problemOf(fields: List<String>): Problem? {
        val (code, state, error) = fields
        val (count, first, last) = fields.subList(REASONS, FIELDS - 1).map { it.toLongOrNull() ?: UNREADABLE }
        val isKnown = (state.isEmpty() || ProblemState.entries.withKey(state) != null) &&
            (error.isEmpty() || ProblemReason.entries.withKey(error) != null)
        val isCounted = count in 1..Int.MAX_VALUE && first in 0..last
        return ProblemCode.entries.withKey(code)?.takeIf { isKnown && isCounted }?.let { known ->
            Problem(
                code = known,
                state = ProblemState.entries.withKey(state),
                error = ProblemReason.entries.withKey(error),
                count = count.toInt(),
                firstAtMillis = first,
                lastAtMillis = last,
                actions = fields.last().split(LIST).mapNotNull { ReportAction.entries.withKey(it) }
                    .takeLast(ProblemLog.MAX_ACTIONS),
            )
        }
    }

    /** The fields before the numbers: code, state and error. */
    private const val REASONS = 3

    /** Stands for a field that is no number; no count and no time is ever negative. */
    private const val UNREADABLE = -1L

    private fun <V : CatalogueValue> List<V>.withKey(key: String): V? = firstOrNull { it.key == key }
}
