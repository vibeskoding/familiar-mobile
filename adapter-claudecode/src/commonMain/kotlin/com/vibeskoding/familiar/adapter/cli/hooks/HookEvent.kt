package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.adapter.cli.StrictJsonScanner
import com.vibeskoding.familiar.adapter.cli.string
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.model.isSessionUuid
import com.vibeskoding.familiar.core.result.getOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Why a hook stopped waiting. */
public enum class HookEnd(internal val key: String) {
    Decided("decided"),
    Refused("refused"),
    Cancelled("cancelled"),
    TimedOut("timeout"),
    Stopped("stopped"),
    Removed("removed"),
    Orphaned("orphaned"),
}

/** What a hook says about the tool use it saw. [inputHash] names the tool input without telling it. */
public data class ToolUse(val tool: String, val inputHash: String)

/** One line of the hook's event file (host-package/README.md). It is untrusted and carries no text of the session. */
public sealed interface HookEvent {
    public val session: SessionId

    /** A request waits under [id] until [until], in epoch seconds of the computer's clock. */
    public data class Asked(
        override val session: SessionId,
        val id: String,
        val hash: String,
        val until: Long,
        val use: ToolUse,
    ) : HookEvent

    /** A request that is too large for a card: it is answered in the terminal. */
    public data class TooLarge(override val session: SessionId) : HookEvent

    /** The hook of the request [id] ended. */
    public data class Ended(override val session: SessionId, val id: String, val reason: HookEnd) : HookEvent

    /**
     * Something happened in the session. [mode] is its permission mode when the computer said it, and [agent] the
     * sub-agent it happened in, null for the main one.
     */
    public data class Happened(
        override val session: SessionId,
        val event: String,
        val mode: String?,
        val agent: String?,
        val use: ToolUse?,
    ) : HookEvent

    public companion object {
        /** Longest line that is read; a hook writes far less. */
        private const val MAX_LINE = 2_048
        private const val VERSION = 1L
        private val ID = Regex("[0-9a-f]{32}")
        private val HASH = Regex("[0-9a-f]{64}")

        /** True for the id of a request, which also names files on the computer. */
        internal fun isRequestId(id: String): Boolean = ID.matches(id)

        /** The event on [line], or null for a torn, unknown or oversized line. O(length). */
        public fun parse(line: String): HookEvent? {
            val fields = fieldsOf(line)?.takeIf { it["v"].number() == VERSION } ?: return null
            val session = fields["session"].string()?.takeIf(::isSessionUuid)
                ?.let { SessionId.parse(it.lowercase()).getOrNull() }
            return session?.let { read(fields, it) }
        }

        private fun fieldsOf(line: String): JsonObject? =
            if (line.length > MAX_LINE || !StrictJsonScanner(line).isValid()) {
                null
            } else {
                Json.parseToJsonElement(line) as? JsonObject
            }

        private fun read(fields: JsonObject, session: SessionId): HookEvent? {
            val id = fields["id"].string()?.takeIf(::isRequestId)
            return when (fields["what"].string()) {
                "request" -> id?.let { asked(fields, session, it) }
                "large" -> TooLarge(session)
                "end" -> id?.let { ended(fields, session, it) }
                "state" -> happened(fields, session)
                else -> null
            }
        }

        private fun ended(fields: JsonObject, session: SessionId, id: String): Ended? =
            HookEnd.entries.find { it.key == fields["reason"].string() }?.let { Ended(session, id, it) }

        private fun happened(fields: JsonObject, session: SessionId): Happened? = fields["event"].string()?.let {
            val mode = fields["mode"].string()?.ifEmpty { null }
            Happened(session, it, mode, fields["agent"].string()?.ifEmpty { null }, useOf(fields))
        }

        private fun asked(fields: JsonObject, session: SessionId, id: String): Asked? {
            val hash = fields["hash"].string()?.takeIf(HASH::matches)
            val until = fields["until"].number()
            val use = useOf(fields)
            return if (hash == null || until == null || use == null) null else Asked(session, id, hash, until, use)
        }

        private fun useOf(fields: JsonObject): ToolUse? {
            val tool = fields["tool"].string()?.ifEmpty { null }
            val input = fields["input"].string()?.takeIf(HASH::matches)
            return if (tool == null || input == null) null else ToolUse(tool, input)
        }

        private fun JsonElement?.number(): Long? = (this as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
    }
}
