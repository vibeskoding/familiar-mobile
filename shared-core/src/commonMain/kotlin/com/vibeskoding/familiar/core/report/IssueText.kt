package com.vibeskoding.familiar.core.report

import com.vibeskoding.familiar.core.format.LocalTimes

private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val MILLIS_DIGITS = 3
private const val SECONDS_DIGITS = 2
private const val SHORTEST_FENCE = 3

/** Characters that would end a table cell, open HTML or start formatting. */
private const val CELL_SYNTAX = """\|<>`*_[]"""

/** Between an @ and a name it keeps GitHub from telling that person. */
private const val NO_MENTION = "\u200B"

/** The issue is read in every time zone, so its times are UTC. */
private val universal = LocalTimes { 0 }
private val closedCode = Regex("[a-z][a-zA-Z.-]{0,60}")

/** The parts of the text of an issue, in the Markdown of GitHub. The layout is the app's: no text can change it. */
internal object IssueText {
    const val NOT_PROVIDED = "Not provided"

    /**
     * The hidden line by which two reports of one problem are recognised, the same on both products. Only a feature and
     * a code of the catalogue go in; anything else reads `none`.
     */
    fun fingerprint(feature: ReportFeature, code: String?): String {
        val known = code?.takeIf(closedCode::matches) ?: "none"
        return "<!-- familiar-report v=1 feature=${feature.key} code=$known -->"
    }

    fun table(head: List<String>, rows: List<List<String>>): String =
        (listOf(row(head), head.joinToString("|", "|", "|") { "---" }) + rows.map { row(it.map(::cell)) })
            .joinToString("\n")

    /** [text] as a block that nothing in it can close: its fence is longer than any run of backticks inside. */
    fun fenced(text: String): String {
        var longest = 0
        var run = 0
        text.forEach {
            run = if (it == '`') run + 1 else 0
            longest = maxOf(longest, run)
        }
        val fence = "`".repeat(maxOf(SHORTEST_FENCE, longest + 1))
        return "${fence}text\n$text\n$fence"
    }

    /** `name: value` lines as a table; a line without a colon is a row of its own. */
    fun environmentTable(text: String): String {
        val rows = text.lines().map(String::trim).filter(String::isNotEmpty)
            .map { line -> listOf(line.substringBefore(": "), line.substringAfter(": ", missingDelimiterValue = "")) }
        return if (rows.isEmpty()) NOT_PROVIDED else table(listOf("Item", "Value"), rows)
    }

    /** `2026-12-25T01:02:03.004Z`. */
    fun utc(epochMillis: Long): String {
        val seconds = epochMillis.floorDiv(MILLIS_PER_SECOND)
        val part = seconds.mod(SECONDS_PER_MINUTE).toString().padStart(SECONDS_DIGITS, '0')
        val millis = epochMillis.mod(MILLIS_PER_SECOND).toString().padStart(MILLIS_DIGITS, '0')
        return "${universal.date(epochMillis)}T${universal.time(epochMillis)}:$part.${millis}Z"
    }

    private fun row(cells: List<String>) = cells.joinToString(" | ", "| ", " |")

    private fun cell(value: String): String = buildString(value.length) {
        value.forEach {
            if (it in CELL_SYNTAX) append('\\')
            append(it)
            if (it == '@') append(NO_MENTION)
        }
    }
}
