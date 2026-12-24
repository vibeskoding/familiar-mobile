package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.adapter.cli.JsonTokens
import com.vibeskoding.familiar.adapter.cli.StrictJsonScanner
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive

/** One member of a JSON object exactly as written: [key] with its quotes, [value] without the space around it. */
internal data class JsonMember(val key: String, val value: String)

/** An open array (no [keys]) or object, whose names so far are [keys]. */
private class Level(val keys: MutableSet<String>?) {
    var expectsKey = keys != null
}

/**
 * The members of the outermost object of [text], as written. Null when the text is not one JSON object, when any
 * object in it has a name twice (two readers could then see two different requests), or when an outer name is written
 * with an escape. Time and space O(n).
 */
internal fun jsonMembers(text: String): List<JsonMember>? {
    if (!StrictJsonScanner(text).isValid() || !text.trimStart().startsWith('{')) return null
    return MemberReader(text).read()
}

private class MemberReader(private val text: String) {
    private val open = ArrayDeque<Level>()
    private val members = mutableListOf<JsonMember>()
    private var key: String? = null
    private var valueFrom = 0
    private var sound = true

    fun read(): List<JsonMember>? {
        var at = 0
        while (at < text.length && sound) at = step(at)
        return members.takeIf { sound }
    }

    /** The grammar was checked before, so only the characters that change the structure matter here. */
    private fun step(at: Int): Int {
        when (text[at]) {
            '"' -> return stringAt(at)
            '{' -> open.addLast(Level(mutableSetOf()))
            '[' -> open.addLast(Level(null))
            '}', ']' -> close(at)
            ',' -> nextMember(at)
            ':' -> if (open.size == 1) valueFrom = at + 1
            else -> Unit
        }
        return at + 1
    }

    private fun stringAt(at: Int): Int {
        val end = JsonTokens.stringEnd(text, at)
        val level = open.last()
        if (level.expectsKey) {
            level.expectsKey = false
            named(level, text.substring(at, end))
        }
        return end
    }

    private fun named(level: Level, written: String) {
        val escaped = '\\' in written
        val name = if (escaped) Json.parseToJsonElement(written).jsonPrimitive.content else written.trim('"')
        val outer = open.size == 1
        if (level.keys?.add(name) != true || (outer && escaped)) sound = false
        if (outer) key = written
    }

    private fun nextMember(at: Int) {
        if (open.size == 1) endValue(at)
        val level = open.last()
        level.expectsKey = level.keys != null
    }

    private fun close(at: Int) {
        if (open.size == 1) endValue(at)
        open.removeLast()
    }

    private fun endValue(until: Int) {
        key?.let { members += JsonMember(it, text.substring(valueFrom, until).trim()) }
        key = null
    }
}
