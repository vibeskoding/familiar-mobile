package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.readTree
import com.vibeskoding.familiar.adapter.cli.string
import com.vibeskoding.familiar.core.cache.IsoUtc
import com.vibeskoding.familiar.core.model.isSessionUuid
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

private const val MILLIS_PER_SECOND = 1000L

/** A record may be this much older than the time taken just before the launch: that time has whole seconds only. */
private const val SLACK_MILLIS = 1000L

/** What a record says of a job that has no worktree of its own. */
private const val NOT_ISOLATED = "none"

/** The job a launch named: whether it was listed before, and when the launch began (epoch seconds of the computer). */
internal data class LaunchedJob(val id: String, val wasListed: Boolean, val sinceSeconds: Long?)

/** What the command keeps on the disk about one job; untrusted, and `null` where a field is missing. */
internal data class JobRecord(
    val sessionId: String?,
    val copiedFrom: String?,
    val createdAtMillis: Long?,
    val hasWorktree: Boolean,
    /**
     * True only when the record says that the job works in the folder of its session. Removing any other job may delete
     * a worktree with it, so a missing or an unknown word counts as not shared.
     */
    val sharesFolder: Boolean = false,
    /** The session the job belongs to: its own `sessionId`, and `resumeSessionId` only when it has none. */
    val owner: String? = sessionId,
) {
    /**
     * True when removing the job loses nothing: [job] was made by this launch as a copy of [source] and has no
     * worktree, which the command would delete with it. Whether it has a conversation is checked on the computer.
     */
    fun isEmptyCopyOf(source: String, job: LaunchedJob): Boolean {
        val isNew = !job.wasListed && createdAtMillis != null && job.sinceSeconds != null &&
            createdAtMillis >= job.sinceSeconds * MILLIS_PER_SECOND - SLACK_MILLIS
        return isNew && copiedFrom == source && !hasWorktree && sessionId?.let(::isSessionUuid) == true
    }

    companion object {
        fun parse(text: String): JobRecord? = (readTree(text) as? JsonObject)?.let { job ->
            JobRecord(
                sessionId = job["sessionId"].string(),
                copiedFrom = job["copiedFromSessionId"].string(),
                createdAtMillis = job["createdAt"].string()?.let(IsoUtc::parseMillis),
                // Anything but an absent one counts: a wrong guess would let the command delete a folder.
                hasWorktree = job["worktreePath"].let { it != null && it != JsonNull && it.string() != "" },
                sharesFolder = job["bgIsolation"].string() == NOT_ISOLATED,
                owner = job[if ("sessionId" in job) "sessionId" else "resumeSessionId"].string(),
            )
        }
    }
}
