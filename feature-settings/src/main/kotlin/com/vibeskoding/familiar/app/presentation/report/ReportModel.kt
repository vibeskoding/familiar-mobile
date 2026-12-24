package com.vibeskoding.familiar.app.presentation.report

import com.vibeskoding.familiar.core.report.IssueReport
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.ReportFeature
import com.vibeskoding.familiar.core.report.ReportForm
import com.vibeskoding.familiar.core.report.issueReportOf
import com.vibeskoding.familiar.core.report.redact.KnownNames
import com.vibeskoding.familiar.core.report.redact.Redactor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

/** The preview is written when the typing has rested this long (SC-81). */
internal const val QUIET_MILLIS = 150L

/** What a report reads from the phone; asked each time the sheet opens. */
class ReportSources(
    /** The names to hide, or null when they cannot be read. */
    val known: suspend () -> KnownNames?,
    /** `name: value` lines about the app and the phone. */
    val environment: suspend () -> String,
    val agent: String,
    /** Settings files of the agent that everybody has, so their paths may stay. */
    val publicFiles: List<String>,
    /** [known] holds the texts of the chats, so pasted chat is recognised. */
    val knowsChat: Boolean,
)

/** Everything a report is written from; two equal requests give the same report. */
private data class Request(
    val problem: Problem?,
    val feature: ReportFeature,
    val note: String,
    val hides: List<String>,
    val files: List<String>,
)

private class Asked(val problems: List<Problem>, val draft: Draft) {
    val request = Request(
        problem = picked(),
        feature = draft.feature,
        note = draft.note,
        hides = draft.hides,
        files = listOf(IssueReport.DIAGNOSTICS_FILE) + draft.pictures.map { it.fileName },
    )

    /** The problem the person or the link named, or the newest one when that one is gone. */
    private fun picked(): Problem? = when (val pick = draft.pick) {
        Pick.Latest -> problems.firstOrNull()
        is Pick.OfCode -> problems.firstOrNull { it.code == pick.code } ?: problems.firstOrNull()
        is Pick.This -> problems.firstOrNull { it.isSameKind(pick.problem) } ?: problems.firstOrNull()
        Pick.None -> null
    }
}

private class Written(val request: Request, val report: IssueReport)

private fun Problem.isSameKind(other: Problem) = code == other.code && state == other.state && error == other.error

/**
 * The state holder of the report sheet (US-108, US-212, US-213). It outlives the sheet, so a note survives a close, a
 * resize and a fold; the note and the hidden texts are forgotten once the issue page opens, and everything when
 * "Problem reports" is turned off. The report is written in [compute], never on the main thread.
 */
class ReportModel(
    private val problems: Flow<List<Problem>>,
    isOn: Flow<Boolean>,
    private val sources: ReportSources,
    outlets: ReportOutlets,
    scope: CoroutineScope,
    private val compute: CoroutineDispatcher = Dispatchers.Default,
) {
    private val store = DraftStore()
    val writing = ReportWriting(store)
    val pictures = ReportPictures(store)
    val sending = ReportSending(store, outlets)

    init {
        scope.launch { isOn.collect { if (!it) sending.forget() } }
    }

    /** The names and the chat are read and hashed in [compute], when the sheet opens. */
    val ui: Flow<ReportUi> = flow {
        val known = sources.known()
        val environment = sources.environment()
        emitAll(screens(known, environment))
    }.flowOn(compute)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun screens(known: KnownNames?, environment: String): Flow<ReportUi> {
        val asked = combine(problems.map { list -> list.sortedByDescending { it.lastAtMillis } }, store.draft, ::Asked)
        val written: Flow<Written?> = asked.map { it.request }
            .distinctUntilChanged()
            .mapLatest<Request, Written?> { request ->
                delay(QUIET_MILLIS)
                // Without the names of this phone there is no report: what is not written cannot leave.
                known?.let { Written(request, reportOf(request, it, environment)) }
            }
            .flowOn(compute)
            .onStart { emit(null) }
        return combine(asked, written) { now, last -> screenOf(now, last).copy(isUnsafe = known == null) }
    }

    private fun reportOf(request: Request, known: KnownNames, environment: String): IssueReport {
        val form = ReportForm(
            request.problem,
            request.feature,
            request.note,
            sources.agent,
            environment,
            request.files,
        )
        return issueReportOf(form, Redactor(known, request.hides, sources.publicFiles))
    }

    private fun screenOf(asked: Asked, written: Written?): ReportUi {
        val draft = asked.draft
        val isCurrent = written?.request == asked.request
        return ReportUi(
            problems = asked.problems,
            picked = asked.request.problem,
            feature = draft.feature,
            agent = sources.agent,
            note = draft.note,
            hiddenTexts = draft.hides.size,
            report = written?.report,
            isCurrent = isCurrent,
            isChecked = isCurrent && draft.checked == written.report.words,
            pictures = draft.pictures,
            editing = draft.pictures.firstOrNull { it.id == draft.editing },
            failure = draft.failure,
            knowsChat = sources.knowsChat,
            sent = draft.sent,
        )
    }
}
