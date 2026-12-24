package com.vibeskoding.familiar.app.adapter.report

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.data.PhoneState
import kotlinx.coroutines.flow.first

/** The ends of a process that the person sees as "the app closed by itself". */
private val UNEXPECTED = setOf(
    ApplicationExitInfo.REASON_CRASH,
    ApplicationExitInfo.REASON_CRASH_NATIVE,
    ApplicationExitInfo.REASON_ANR,
    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
)

/**
 * Learns from Android how earlier processes of the app ended, so a crash needs no handler of our own and no crash
 * service (DEC-33). Only the fact is recorded: the message and the stack trace are never read.
 */
internal class PastExits(private val context: Context, private val phoneState: PhoneState) {
    /** Records one problem when the app closed by itself since the last call. */
    suspend fun recordNew(recorder: ProblemRecorder) {
        val exits = context.getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(context.packageName, 0, 0)
        // A store that cannot be read says nothing about what was seen, so nothing is counted then.
        val stored = phoneState.entries(NAMESPACE).first().getOrNull() ?: return
        val seen = stored[SEEN]?.toLongOrNull() ?: Long.MIN_VALUE
        val unseen = exits.filter { it.timestamp > seen }
        if (unseen.isNotEmpty()) {
            phoneState.write(NAMESPACE, mapOf(SEEN to unseen.maxOf { it.timestamp }.toString()))
            if (unseen.any { it.reason in UNEXPECTED }) recorder.problem(ProblemCode.AppClosed)
        }
    }

    private companion object {
        const val NAMESPACE = "settings.exits"
        const val SEEN = "seen"
    }
}
