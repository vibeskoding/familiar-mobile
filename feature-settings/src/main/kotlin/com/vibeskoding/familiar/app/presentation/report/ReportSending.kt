package com.vibeskoding.familiar.app.presentation.report

import com.vibeskoding.familiar.core.report.IssueLink
import com.vibeskoding.familiar.core.report.IssueReport

/** The ways out of the app; each answers false when it did not work. */
class ReportOutlets(val browse: (address: String) -> Boolean, val copy: (text: String) -> Boolean)

/** How the report leaves the app, and how it ends. */
class ReportSending internal constructor(private val store: DraftStore, private val outlets: ReportOutlets) {
    /** Opens the issue page with [shown], which the person must have checked. */
    fun open(shown: IssueReport) {
        if (store.draft.value.checked != shown.words) return
        val link = IssueLink.of(shown)
        val paste = when {
            link.clipboard == null -> Paste.None
            outlets.copy(shown.body) -> Paste.FromClipboard
            else -> Paste.FromFile
        }
        if (outlets.browse(link.url)) {
            store.keep {
                // The numbers of the pictures go on, so no two share a name.
                Draft(pictures = it.pictures, picturesAdded = it.picturesAdded, sent = SentReport(shown, paste))
            }
        } else {
            failed(ReportFailure.NoBrowser)
        }
    }

    fun copyReport(shown: IssueReport) = copy(shown.file)

    fun copyLink(shown: IssueReport) = copy(IssueLink.of(shown).url)

    fun failed(failure: ReportFailure) = store.keep { it.copy(failure = failure) }

    /** A copy or a file was written, so an earlier failure is over. */
    fun done() = store.keep { it.copy(failure = null) }

    /** Ends this report: the next one starts empty. */
    fun forget() = store.keep { Draft() }

    private fun copy(text: String) {
        if (outlets.copy(text)) done() else failed(ReportFailure.NotCopied)
    }
}
