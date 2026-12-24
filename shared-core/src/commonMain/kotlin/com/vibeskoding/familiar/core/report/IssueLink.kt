package com.vibeskoding.familiar.core.report

private const val ISSUE_PAGE = "https://github.com/vibeskoding/familiar-mobile/issues/new"
private const val FORM = "bug_report.yml"
private const val PASTE_NOTE =
    "The report is too long for a link. It is on your clipboard: replace this line by pasting it here."
private const val HEX = 16
private const val BYTE = 0xFF
private const val ESCAPE_DIGITS = 2

/** The characters a form leaves as they are (`application/x-www-form-urlencoded`). */
private val unescaped = (('a'..'z') + ('A'..'Z') + ('0'..'9') + "*-._".toList()).toSet()

/**
 * The address of a new issue with the form filled in. Only this function builds one, so no other host or path can be
 * opened.
 *
 * @property clipboard the whole report when it does not fit into an address; the person pastes it. Nothing is cut.
 */
public class IssueLink private constructor(public val url: String, public val clipboard: String?) {
    public companion object {
        /**
         * GitHub answered 302 at 6,000 characters, 500 at 7,000 and 414 at 8,200 (measured by familiar-vscode,
         * 2026-12-22): a technical limit of the page, not of the report.
         */
        public const val MAX_URL_LENGTH: Int = 6_000

        public fun of(report: IssueReport): IssueLink {
            val base = listOf("template" to FORM, "title" to report.title, "feature" to report.featureLabel)
            val whole = address(base + ReportSection.entries.map { it.id to report.sections.getValue(it) })
            if (whole.length <= MAX_URL_LENGTH) return IssueLink(whole, clipboard = null)
            val short = listOf(ReportSection.Summary, ReportSection.Cause)
                .zip(listOf(report.sections.getValue(ReportSection.Summary), PASTE_NOTE))
            return IssueLink(address(base + short.map { (section, text) -> section.id to text }), report.body)
        }
    }
}

private fun address(fields: List<Pair<String, String>>): String =
    fields.joinToString("&", "$ISSUE_PAGE?") { (name, value) -> "$name=${formEncoded(value)}" }

private fun formEncoded(text: String): String = buildString(text.length) {
    text.encodeToByteArray().forEach { byte ->
        val character = (byte.toInt() and BYTE).toChar()
        when (character) {
            in unescaped -> append(character)
            ' ' -> append('+')
            else -> append('%').append(character.code.toString(HEX).uppercase().padStart(ESCAPE_DIGITS, '0'))
        }
    }
}
