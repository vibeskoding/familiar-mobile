package com.vibeskoding.familiar.adapter.cli.agents

import com.vibeskoding.familiar.adapter.cli.jsonTree
import com.vibeskoding.familiar.adapter.cli.sessions.jsonText
import com.vibeskoding.familiar.adapter.cli.string
import com.vibeskoding.familiar.core.cache.IsoUtc
import com.vibeskoding.familiar.core.transcript.AgentAction
import com.vibeskoding.familiar.core.transcript.AgentEnd
import com.vibeskoding.familiar.core.transcript.AgentFacts
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.toolKindOf
import kotlinx.serialization.json.JsonObject

private const val FILE_PREFIX = "agent-"
private const val FILE_SUFFIX = ".jsonl"

/** What one agent's file gained: [facts] of the bytes from [start] on, or of the whole file when that is 0. */
internal data class AgentLine(val start: Long, val facts: AgentFacts) {
    companion object {
        /** Reads the [fields] after the mark of a fact line; `null` when they are not one. O(length of the line). */
        fun parse(fields: List<String>): AgentLine? {
            fun field(at: Field): String? = fields.getOrNull(at.ordinal)?.ifEmpty { null }
            fun text(at: Field): String? = field(at)?.let(::jsonText)?.ifBlank { null }
            val name = field(Field.Path)?.substringAfterLast('/')
            val id = name?.takeIf { it.startsWith(FILE_PREFIX) && it.endsWith(FILE_SUFFIX) }
                ?.removeSurrounding(FILE_PREFIX, FILE_SUFFIX)?.let(AgentId::parse)
            val start = field(Field.Start)?.toLongOrNull()
            if (fields.size != Field.entries.size || id == null || start == null) return null
            val about = field(Field.About)?.let(::jsonTree) as? JsonObject
            val facts = AgentFacts(
                id = id,
                callId = about?.get("toolUseId").string(),
                type = about?.get("agentType").string() ?: about?.get("name").string(),
                task = about?.get("description").string()?.ifBlank { null } ?: text(Field.Prompt),
                startedAtMillis = field(Field.First)?.let(IsoUtc::parseMillis),
                lastAtMillis = field(Field.Last)?.let(IsoUtc::parseMillis),
                tools = field(Field.Tools)?.toLongOrNull() ?: 0L,
                tokens = field(Field.Tokens)?.toLongOrNull(),
                model = text(Field.Model)?.let(::readableModel),
                end = endOf(field(Field.End)),
                last = text(Field.Said).let { said ->
                    val tool = text(Field.Tool)
                    if (tool == null && said == null) null else AgentAction(tool?.let(::toolKindOf), said.orEmpty())
                },
                calls = field(Field.Calls)?.split(CALL_SEPARATOR).orEmpty().toSet(),
            )
            return AgentLine(start, facts)
        }

        private fun endOf(word: String?): AgentEnd? = when (word) {
            "done" -> AgentEnd.Done
            "failed" -> AgentEnd.Failed
            "stopped" -> AgentEnd.Stopped
            else -> null
        }
    }

    /** The fields of a fact line after its mark, in order. */
    private enum class Field {
        File,
        Size,
        Start,
        Finish,
        Path,
        About,
        First,
        Last,
        Tools,
        Tokens,
        Model,
        End,
        Tool,
        Said,
        Calls,
        Prompt,
    }
}

/** What is known of an agent after its file gained [line]. A file read from its start replaces what was known. */
internal fun AgentFacts?.after(line: AgentLine): AgentFacts {
    val new = line.facts
    if (this == null || line.start == 0L) return new
    return new.copy(
        callId = new.callId ?: callId,
        type = new.type ?: type,
        task = task ?: new.task,
        startedAtMillis = startedAtMillis ?: new.startedAtMillis,
        lastAtMillis = new.lastAtMillis ?: lastAtMillis,
        tools = tools + new.tools,
        tokens = new.tokens ?: tokens,
        model = new.model ?: model,
        // A part without a line of the conversation says nothing about the end.
        end = if (new.lastAtMillis == null) end else new.end,
        last = new.last ?: last,
        calls = if (new.calls.isEmpty()) calls else calls + new.calls,
    )
}
