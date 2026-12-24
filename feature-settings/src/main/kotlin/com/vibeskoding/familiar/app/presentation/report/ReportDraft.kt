package com.vibeskoding.familiar.app.presentation.report

import com.vibeskoding.familiar.core.report.IssueReport
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ReportFeature
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Which recorded problem the report is about. */
internal sealed interface Pick {
    data object Latest : Pick

    data class OfCode(val code: ProblemCode) : Pick

    data class This(val problem: Problem) : Pick

    data object None : Pick
}

/** What the person chose and wrote; it lives in memory only (US-212.5). */
internal data class Draft(
    val pick: Pick = Pick.Latest,
    val feature: ReportFeature = ReportFeature.Other,
    val note: String = "",
    val hides: List<String> = emptyList(),
    val pictures: List<ReportPicture> = emptyList(),
    val picturesAdded: Int = 0,
    /** The picture that is open in the blackout editor. */
    val editing: Int? = null,
    /** The title and body that the person said they checked. */
    val checked: Pair<String, String>? = null,
    val failure: ReportFailure? = null,
    val sent: SentReport? = null,
)

/** What a person checks: a tick holds for one title and body. */
internal val IssueReport.words: Pair<String, String> get() = title to body

/** The one draft of the process; every change of it is atomic, so it may come from any thread. */
internal class DraftStore {
    private val held = MutableStateFlow(Draft())
    val draft: StateFlow<Draft> = held.asStateFlow()

    /** A change that leaves the report and the pictures as they are. */
    fun keep(edit: (Draft) -> Draft) = held.update(edit)

    /** A change of what is reported, which takes the tick and the last failure away. */
    fun change(edit: (Draft) -> Draft) = held.update { edit(it).copy(checked = null, failure = null) }
}
