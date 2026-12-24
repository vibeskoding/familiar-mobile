package com.vibeskoding.familiar.app.presentation.about

import com.vibeskoding.familiar.core.connection.BackgroundStop
import com.vibeskoding.familiar.core.report.Diagnostics
import com.vibeskoding.familiar.core.report.DiagnosticsFile
import com.vibeskoding.familiar.core.report.DiagnosticsInput
import com.vibeskoding.familiar.core.report.JournalLine
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.redact.KnownName
import com.vibeskoding.familiar.core.report.redact.KnownNames
import com.vibeskoding.familiar.core.report.redact.NameKind
import com.vibeskoding.familiar.core.report.redact.Redactor
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.computer.ComputerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Gathers what the diagnostics export holds (US-081). */
internal class DiagnosticsSource(
    private val environment: () -> String,
    private val computers: ComputerRepository,
    private val stops: Flow<List<BackgroundStop>>,
    private val problems: Flow<List<Problem>>,
    private val log: suspend () -> List<JournalLine>,
) {
    /**
     * The files of the archive, each one through the redactor with the names of the saved computers, although none of
     * them is asked for. Null when the computers cannot be read: without their names nothing may leave the phone.
     */
    suspend fun files(): List<DiagnosticsFile>? {
        val saved = computers.computers().first().getOrNull() ?: return null
        val names = saved.flatMap {
            listOf(
                KnownName(it.label, NameKind.Computer),
                KnownName(it.address.host, NameKind.Host),
                KnownName(it.address.username, NameKind.User),
            )
        }
        val redactor = Redactor(KnownNames(names.distinct()))
        val input = DiagnosticsInput(environment(), saved.size, stops.first(), problems.first(), log())
        return Diagnostics.files(input).map { it.copy(text = redactor.redact(it.text).text) }
    }
}
