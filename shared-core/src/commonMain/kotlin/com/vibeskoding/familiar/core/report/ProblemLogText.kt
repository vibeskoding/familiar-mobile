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

    public fun read(text: String): ProblemLog =
        ProblemLog(text.lineSequence().mapNotNull(::problemOf).toList().takeLast(ProblemLog.MAX_PROBLEMS))

    private fun problemOf(line: String): Problem? {
        val fields = line.split(FIELD, limit = FIELDS + 1)
        if (fields.size != FIELDS) return null
        val (code, state, error, count) = fields
        val (first, last, actions) = fields.drop(COUNTED)
        val problem = Problem(
            code = ProblemCode.entries.withKey(code) ?: return null,
            state = ProblemState.entries.withKey(state),
            error = ProblemError.entries.withKey(error),
            count = count.toIntOrNull() ?: return null,
            firstAtMillis = first.toLongOrNull() ?: return null,
            lastAtMillis = last.toLongOrNull() ?: return null,
            actions = actions.split(LIST).mapNotNull { ReportAction.entries.withKey(it) }
                .takeLast(ProblemLog.MAX_ACTIONS),
        )
        val isWhole = problem.state?.key.orEmpty() == state && problem.error?.key.orEmpty() == error
        return problem.takeIf { isWhole && it.count > 0 && it.firstAtMillis <= it.lastAtMillis }
    }

    /** The fields before the times. */
    private const val COUNTED = 4

    private fun <V : CatalogueValue> List<V>.withKey(key: String): V? = firstOrNull { it.key == key }
}
