package com.vibeskoding.familiar.app.settings

import android.net.Uri
import com.vibeskoding.familiar.app.adapter.report.ReportFiles
import com.vibeskoding.familiar.app.adapter.report.zipOf
import com.vibeskoding.familiar.app.presentation.about.DiagnosticsSource
import com.vibeskoding.familiar.app.presentation.about.UsageUi
import com.vibeskoding.familiar.app.presentation.about.usageUi
import com.vibeskoding.familiar.host.data.ActivityJournal
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Usage and Diagnostics of the About page (US-080, US-081). [scope] lives as long as the process. */
internal class AboutPorts(
    private val journal: ActivityJournal,
    today: () -> Long,
    private val diagnostics: DiagnosticsSource,
    private val files: ReportFiles,
    private val scope: CoroutineScope,
    /** Where the archive is made and written. */
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val failed = MutableStateFlow(false)

    val usage: Flow<UsageUi> = journal.usage.map { usageUi(it, today()) }

    /** The last export could not be written. */
    val exportFailed: StateFlow<Boolean> = failed

    fun opened() = journal.opened()

    fun resetUsage() = journal.resetUsage()

    fun export(target: Uri) {
        scope.launch {
            failed.value = false
            val isSaved = withContext(io) {
                val content = diagnostics.files()
                content != null && files.write(target, zipOf(content))
            }
            failed.value = !isSaved
        }
    }
}
