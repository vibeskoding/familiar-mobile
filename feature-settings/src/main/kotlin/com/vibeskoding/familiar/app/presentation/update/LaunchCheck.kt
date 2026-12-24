package com.vibeskoding.familiar.app.presentation.update

import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.update.AppUpdates
import kotlinx.coroutines.flow.first

/**
 * Looks for an update when the app opens and keeps the daily job planned (US-073.1).
 *
 * Nothing is asked before the person has a computer: the set-up says first what GitHub gets to see (US-073.5).
 */
internal class LaunchCheck(
    private val computers: ComputerRepository,
    private val updates: AppUpdates,
    private val planDailyJob: () -> Unit,
) {
    suspend fun start() {
        computers.computers().first { it.getOrNull().orEmpty().isNotEmpty() }
        planDailyJob()
        updates.check()
    }
}
