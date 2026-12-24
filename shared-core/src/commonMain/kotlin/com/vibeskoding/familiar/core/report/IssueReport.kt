package com.vibeskoding.familiar.core.report

import com.vibeskoding.familiar.core.report.redact.HiddenKind
import com.vibeskoding.familiar.core.report.redact.Redactor

/** Between two paragraphs. */
private const val GAP = "\n\n"
private const val NO_CAUSE = "Reported by the user"
private const val NO_EFFECT = "No failure was recorded"

/** The parts of an issue in their order; [id] is the field of the form that a link fills. */
public enum class ReportSection(public val id: String, internal val heading: String) {
    Summary("summary", "Summary"),
    Cause("cause", "Cause"),
    Effect("effect", "Effect"),
    Expected("expected", "Expected"),
    Steps("steps", "Steps to reproduce"),
    Notes("notes", "User notes"),
    Environment("environment", "Environment"),
    Attachments("attachments", "Attachments"),
}

/** What a report is made of. */
public data class ReportForm(
    /** Null when the person describes something that was not recorded; [feature] says what it is about then. */
    val problem: Problem?,
    val feature: ReportFeature,
    /** Free text; it is never cut. */
    val note: String,
    /** The name of the agent on the computer, as its adapter writes it. */
    val agent: String,
    /** `name: value` lines about the app, the phone and the computer. */
    val environment: String,
    /** The names of the files that the person will attach. */
    val files: List<String> = emptyList(),
)

/** A report as it will be posted, with everything private taken out and counted in [hidden]. */
public class IssueReport internal constructor(
    /** The feature as the issue form names it. */
    internal val featureLabel: String,
    public val title: String,
    internal val sections: Map<ReportSection, String>,
    public val hidden: Map<HiddenKind, Int>,
) {
    /** The issue as GitHub shows a submitted form: for the preview, the clipboard and the file. */
    public val body: String = ReportSection.entries.joinToString(GAP) { "### ${it.heading}$GAP${sections[it]}" }

    /** The whole report as a file, which a person can add to an issue by hand. */
    public val file: String get() = listOf(title, body).joinToString(GAP) + "\n"

    /** `familiar-diagnostics.md`: the environment and every recorded problem, codes only. */
    public fun diagnosticsFile(problems: List<Problem>): String {
        val rows = problems.map { listOf(it.code.key, it.effect, it.count.toString(), IssueText.utc(it.firstAtMillis)) }
        val recorded =
            if (rows.isEmpty()) "None" else IssueText.table(listOf("Code", "Effect", "Count", "First seen (UTC)"), rows)
        val environment = sections[ReportSection.Environment]
        return listOf("# Familiar diagnostics", environment, "## Recorded problems", recorded).joinToString(GAP) + "\n"
    }

    public companion object {
        public const val DIAGNOSTICS_FILE: String = "familiar-diagnostics.md"
        public const val REPORT_FILE: String = "familiar-report.md"
    }
}

/**
 * Writes [form] in the layout shared with Familiar for Visual Studio Code. The app's own words come from closed lists;
 * the texts of the person and of the computer go through [redactor], the environment without the chat it knows.
 * O(length).
 */
public fun issueReportOf(form: ReportForm, redactor: Redactor): IssueReport {
    val problem = form.problem
    val feature = problem?.code?.feature ?: form.feature
    val label = feature.label(form.agent)
    val note = redactor.redact(form.note)
    val environment = redactor.withoutChat().redact(form.environment)
    val cause = problem?.cause ?: NO_CAUSE
    val effect = problem?.effect ?: NO_EFFECT
    val sections = mapOf(
        ReportSection.Summary to summaryOf(feature, label, problem),
        ReportSection.Cause to cause,
        ReportSection.Effect to effect,
        ReportSection.Expected to feature.expected(form.agent),
        ReportSection.Steps to stepsOf(problem),
        ReportSection.Notes to note.text.trim().let { if (it.isEmpty()) NOTHING else IssueText.fenced(it) },
        ReportSection.Environment to IssueText.environmentTable(environment.text),
        ReportSection.Attachments to attachmentsOf(form.files),
    )
    val hidden = (note.hidden.keys + environment.hidden.keys)
        .associateWith { (note.hidden[it] ?: 0) + (environment.hidden[it] ?: 0) }
    return IssueReport(label, "[$label] $cause → $effect", sections, hidden)
}

private const val NOTHING = IssueText.NOT_PROVIDED

private fun summaryOf(feature: ReportFeature, label: String, problem: Problem?): String {
    val rows = listOf(
        "Feature" to label,
        "Severity" to problem?.code?.severity?.name?.lowercase(),
        "Code" to problem?.code?.key,
        "First seen" to problem?.let { IssueText.utc(it.firstAtMillis) },
        "Count" to problem?.count?.toString(),
    ).map { (item, value) -> listOf(item, value ?: NOTHING) }
    return IssueText.fingerprint(feature, problem?.code?.key) + "\n\n" + IssueText.table(listOf("Item", "Value"), rows)
}

private fun stepsOf(problem: Problem?): String = problem?.actions.orEmpty()
    .takeLast(ProblemLog.MAX_ACTIONS)
    .mapIndexed { index, action -> "${index + 1}. ${action.words()}" }
    .joinToString("\n")
    .ifEmpty { NOTHING }

private fun attachmentsOf(files: List<String>): String =
    files.joinToString("\n") { "- [ ] `$it` (check it, then attach it to this issue)" }.ifEmpty { NOTHING }
