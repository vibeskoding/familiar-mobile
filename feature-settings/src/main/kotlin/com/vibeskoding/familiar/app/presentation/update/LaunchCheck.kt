package com.vibeskoding.familiar.app.presentation.update

import com.vibeskoding.familiar.host.update.AppUpdates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Looks for an update when the app opens and keeps the daily job planned (US-073.1).
 *
 * Nothing is asked before the person has been through the set-up ([isSetupDone]): its last step says first what GitHub
 * gets to see (US-073.5).
 */
internal class LaunchCheck(
    private val isSetupDone: Flow<Boolean>,
    private val updates: AppUpdates,
    private val planDailyJob: () -> Unit,
) {
    suspend fun start() {
        isSetupDone.first { it }
        planDailyJob()
        updates.check()
    }
}
