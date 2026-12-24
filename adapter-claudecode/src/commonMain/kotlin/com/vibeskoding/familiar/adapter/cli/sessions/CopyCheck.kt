package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.attachIdFrom
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.connection.HostLink
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Longest wait for a small read. */
internal val READ_TIMEOUT: Duration = 20.seconds

/** The command names a session's own job after the first characters of the session id. */
private const val OWN_JOB_ID_LENGTH = 8

/** What became of a session that was to be continued under its own id. */
internal enum class Continued { Same, CopyRemoved, CopyKept }

/**
 * Checks after a launch that continued [sessionId] whether the command made a copy instead, and removes an empty one
 * that this launch made (DEC-196). [listed] are the jobs of the computer before the launch.
 */
internal class CopyCheck(private val link: HostLink, private val sessionId: String, private val listed: Set<String?>) {
    /** [lines] is what the launch script printed. */
    suspend fun after(lines: Map<String, List<String>>): Continued {
        val job = attachIdFrom(lines[LaunchMark.EXIT]?.getOrNull(1))
        val since = lines[LaunchMark.TIME]?.firstOrNull()?.toLongOrNull()
        return if (job == null || job == sessionId.take(OWN_JOB_ID_LENGTH)) {
            Continued.Same
        } else {
            checked(LaunchedJob(job, job in listed, since))
        }
    }

    private suspend fun checked(job: LaunchedJob): Continued {
        val record = recordOf(link, job.id)
        val copy = record?.sessionId?.takeIf { it != sessionId }
        return when {
            copy == null -> Continued.Same
            record.isEmptyCopyOf(sessionId, job) && remove(job.id, copy) -> Continued.CopyRemoved
            else -> Continued.CopyKept
        }
    }

    private suspend fun remove(jobId: String, copyId: String): Boolean =
        link.run(removeCopyScript(jobId, copyId), READ_TIMEOUT).getOrNull()
            ?.let { LaunchMark.REMOVED in linesOf(it) } == true
}

/** What the computer keeps about the job [jobId], or null when that cannot be read. */
internal suspend fun recordOf(link: HostLink, jobId: String): JobRecord? =
    link.run(recordScript(jobId), READ_TIMEOUT).getOrNull()
        ?.let { JobRecord.parse(linesOf(it)[LaunchMark.RECORD]?.firstOrNull().orEmpty()) }
