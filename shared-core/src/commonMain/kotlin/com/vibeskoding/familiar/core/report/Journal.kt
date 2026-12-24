package com.vibeskoding.familiar.core.report

/** What a line of the technical log is about. */
public enum class JournalKind(override val key: String) : CatalogueValue {
    Opened("app.opened"),
    Problem("problem"),
    Action("action"),
}

/**
 * One line of the technical log (US-081, TE-67). It holds catalogued words only, so nothing the person typed, no name
 * and no text of a computer can be in it.
 */
public data class JournalLine(
    public val atMillis: Long,
    public val kind: JournalKind,
    public val code: ProblemCode? = null,
    public val reason: ProblemReason? = null,
    public val action: ReportAction? = null,
)

/** The stored form of the log: one line each, the parts apart by a space, an absent part written as `-`. */
public object JournalText {
    /** The log keeps this many lines, the newest ones (US-081.1). */
    public const val MAX_LINES: Int = 1_000

    private const val NONE = "-"
    private const val PARTS = 5

    public fun write(lines: List<JournalLine>): String = lines.joinToString("\n") { line ->
        val words = listOf(line.kind.key, line.code?.key, line.reason?.key, line.action?.key)
        "${line.atMillis} " + words.joinToString(" ") { it ?: NONE }
    }

    /** A line that cannot be read is left out, and so is a word this version does not know. */
    public fun read(text: String): List<JournalLine> = text.lineSequence().mapNotNull(::lineOf).toList()

    private fun lineOf(text: String): JournalLine? {
        val parts = text.split(' ').takeIf { it.size == PARTS } ?: return null
        val (at, kind, code, reason, action) = parts
        return at.toLongOrNull()?.let { millis ->
            JournalKind.entries.withKey(kind)?.let { known ->
                JournalLine(
                    atMillis = millis,
                    kind = known,
                    code = ProblemCode.entries.withKey(code),
                    reason = ProblemReason.entries.withKey(reason),
                    action = ReportAction.entries.withKey(action),
                )
            }
        }
    }
}
