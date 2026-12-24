package com.vibeskoding.familiar.app.adapter.background

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.SystemClock
import com.vibeskoding.familiar.core.connection.StopReason
import com.vibeskoding.familiar.host.connection.ProcessEnd
import com.vibeskoding.familiar.host.connection.ProcessEnds
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** All that Android still remembers; it keeps a small number itself. */
private const val ALL_KEPT = 0
private const val ANY_PROCESS = 0

/** Reads from Android how earlier processes of the app ended (US-057.5). */
internal class AndroidProcessEnds(
    private val clock: WallClock,
    private val io: CoroutineDispatcher,
    private val context: () -> Context,
) : ProcessEnds {
    /** The first end counts: a process that Android started later for something else ends too. */
    override suspend fun firstSince(sinceMillis: Long): ProcessEnd? = withContext(io) {
        val context = context()
        context.getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(null, ANY_PROCESS, ALL_KEPT)
            .filter { it.timestamp >= sinceMillis && it.processName == context.packageName }
            .minByOrNull { it.timestamp }
            ?.let { ProcessEnd(it.timestamp, reasonOf(it.reason)) }
            ?: restartSince(sinceMillis)
    }

    /** A phone that was switched off records no end of its apps; when it started again is all that is known. */
    private fun restartSince(sinceMillis: Long): ProcessEnd? {
        val startedMillis = clock.nowMillis() - SystemClock.elapsedRealtime()
        return if (startedMillis > sinceMillis) ProcessEnd(startedMillis, StopReason.Restarted) else null
    }
}

/** What a reason of Android means to the person. */
internal fun reasonOf(androidReason: Int): StopReason = when (androidReason) {
    ApplicationExitInfo.REASON_CRASH,
    ApplicationExitInfo.REASON_CRASH_NATIVE,
    ApplicationExitInfo.REASON_ANR,
    ApplicationExitInfo.REASON_EXIT_SELF,
    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
    -> StopReason.Fault

    ApplicationExitInfo.REASON_USER_REQUESTED -> StopReason.Closed

    ApplicationExitInfo.REASON_PACKAGE_UPDATED -> StopReason.Updated

    ApplicationExitInfo.REASON_UNKNOWN -> StopReason.Unknown

    // Memory, signals, resources, the freezer and every reason a later Android adds: the system ended it.
    else -> StopReason.System
}
