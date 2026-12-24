package com.vibeskoding.familiar.core.session

/**
 * The kinds of files a session keeps on its computer and a delete moves to the trash (DEC-114). [word] is what the
 * manifest of a trash folder calls it, the same as in familiar-vscode, so either product can restore.
 */
public enum class TrashKind(public val word: String) {
    Transcript("transcript"),
    SessionFolder("sessionDir"),
    Job("job"),
    SessionEnvironment("sessionEnv"),
    FileHistory("fileHistory"),
    Tasks("tasks"),
}

/** One file or folder of a session; [path] is relative to the config folder of the CLI, and below a trash folder. */
public data class TrashItem(val kind: TrashKind, val path: String)

/** An item that is there now, with the [files] it holds and their [bytes]. */
public data class PlannedItem(val item: TrashItem, val files: Long, val bytes: Long)

/**
 * What deleting a session would move, and the config folder [root] of the computer it lies in. [running] are the ids of
 * the background jobs of the session that ran when this was read: the question says that the delete stops them, so only
 * these may be stopped. [jobsLeft] are the listed jobs of the session whose folder is not among [items], because their
 * record is missing or cannot be read: they stay on the computer, and the person is told.
 */
public data class DeletePlan(
    val root: String,
    val items: List<PlannedItem>,
    val running: Set<String> = emptySet(),
    val jobsLeft: Set<String> = emptySet(),
) {
    /** True when this plan moves something, or leaves a job behind, that [confirmed] did not say to the person. */
    public fun grewFrom(confirmed: DeletePlan): Boolean {
        val shown = confirmed.items.mapTo(mutableSetOf()) { it.item }
        return items.any { it.item !in shown } || !confirmed.jobsLeft.containsAll(jobsLeft)
    }
}

/** What the manifest of a trash folder says. [title] and [cwd] are untrusted texts of the computer. */
public data class TrashManifest(
    val sessionId: String,
    val cwd: String,
    val title: String,
    val deletedAtMillis: Long,
    val items: List<TrashItem>,
)

/** One folder of the trash, named [folder]; [manifest] is `null` when it cannot be read or breaks its rules. */
public data class TrashEntry(val folder: String, val manifest: TrashManifest?)
