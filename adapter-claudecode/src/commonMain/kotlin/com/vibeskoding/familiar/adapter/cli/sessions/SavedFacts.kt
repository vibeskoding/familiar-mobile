package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.cwdForProjectDir
import com.vibeskoding.familiar.core.digest.JsonEscapes
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRow

private const val MILLIS_PER_SECOND = 1000L
private const val FILE_SUFFIX = ".jsonl"
private const val REPLACEMENT = '\uFFFD'

/** What one conversation file says about itself; every text is untrusted. */
internal data class SavedFacts(
    val sessionId: String,
    val lastActivity: Long,
    val folder: String?,
    val title: String?,
    val forkedFrom: String?,
    val endState: String?,
) {
    /** These facts, with what the short read did not find taken from [older] ones of the same conversation. */
    fun completedBy(older: SavedFacts?): SavedFacts = if (older == null) {
        this
    } else {
        copy(
            folder = folder ?: older.folder,
            title = title ?: older.title,
            forkedFrom = forkedFrom ?: older.forkedFrom,
            endState = endState ?: older.endState,
        )
    }

    companion object {
        /** The facts a listed row already holds, or `null` when it is no saved conversation. */
        fun of(row: SessionRow): SavedFacts? {
            val id = row.sessionId
            val lastActivity = row.lastActivity
            return if (id == null || lastActivity == null) {
                null
            } else {
                SavedFacts(id, lastActivity, row.cwd, row.title, row.forkedFrom, row.endState)
            }
        }

        /** Reads the [fields] after the mark of a fact line; `null` when they are not one. O(length of the line). */
        fun parse(fields: List<String>): SavedFacts? {
            if (fields.size != Field.entries.size) return null
            fun field(at: Field): String? = fields[at.ordinal].ifEmpty { null }
            val path = fields[Field.Path.ordinal].split('/')
            val id = path.last().takeIf { it.endsWith(FILE_SUFFIX) }?.removeSuffix(FILE_SUFFIX)?.let(::validId)
            val seconds = fields[Field.Time.ordinal].toLongOrNull()
            return if (id == null || seconds == null || seconds !in 0..Long.MAX_VALUE / MILLIS_PER_SECOND) {
                null
            } else {
                SavedFacts(
                    sessionId = id,
                    lastActivity = seconds * MILLIS_PER_SECOND,
                    folder = field(Field.Folders)?.let { folderOf(it, path.getOrNull(path.size - 2).orEmpty()) },
                    title = listOf(Field.OwnTitle, Field.AgentTitle, Field.Prompt)
                        .firstNotNullOfOrNull { at -> field(at)?.let(::jsonText)?.trim()?.ifEmpty { null } },
                    forkedFrom = field(Field.ForkSource)?.let(::validId),
                    endState = field(Field.End),
                )
            }
        }

        private fun validId(raw: String): String? = SessionId.parse(raw).getOrNull()?.value

        /** The recorded folder whose name the project folder has (the session may have moved), else the first one. */
        private fun folderOf(raw: String, projectDir: String): String? {
            val folders = raw.split(FOLDER_SEPARATOR).map(::jsonText)
            return cwdForProjectDir(projectDir, folders) ?: folders.firstOrNull()
        }
    }

    /** The fields of a fact line after its mark, in order. */
    private enum class Field { Time, Path, Folders, OwnTitle, AgentTitle, Prompt, ForkSource, End }
}

/**
 * The text of a JSON string from the characters between its quotes. The computer cuts a long text at a byte, so an
 * escape or a character may be broken at the end; the broken part is dropped. O(n).
 */
internal fun jsonText(raw: String): String {
    val text = StringBuilder(raw.length)
    var at = 0
    while (at < raw.length) {
        val escape = if (raw[at] == '\\') JsonEscapes.decode(raw, at) ?: break else null
        text.append(escape?.char ?: raw[at])
        at += escape?.length ?: 1
    }
    return text.toString().trimEnd(REPLACEMENT)
}
