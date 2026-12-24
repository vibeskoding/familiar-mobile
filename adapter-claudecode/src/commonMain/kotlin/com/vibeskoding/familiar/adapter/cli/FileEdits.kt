package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.render.DiffHunk
import com.vibeskoding.familiar.core.render.TextEdit
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val BEFORE = "old_string"
private const val AFTER = "new_string"
private const val EDITS = "edits"
private const val CONTENT = "content"
private const val NEW_SOURCE = "new_source"

/** What a call asks to change, and the [fields] of its input that say so and nothing else. */
internal data class AskedEdits(val edits: List<TextEdit>, val fields: Set<String>)

private val NO_EDITS = AskedEdits(emptyList(), emptySet())

/**
 * The edits the tool [name] is asked for by [input]. An input of another shape gives none, so its fields are shown as
 * they are: a change that is only half understood must not hide the rest.
 */
internal fun editsOf(name: String, input: JsonObject?): AskedEdits = when (name) {
    "Edit" -> editOf(input)?.let { AskedEdits(listOf(it), setOf(BEFORE, AFTER)) }
    "MultiEdit" -> multiEditOf(input?.get(EDITS))
    "Write" -> wholeText(input?.get(CONTENT), start = 1)?.let { AskedEdits(listOf(it), setOf(CONTENT)) }
    "NotebookEdit" -> wholeText(input?.get(NEW_SOURCE), start = null)?.let { AskedEdits(listOf(it), setOf(NEW_SOURCE)) }
    else -> null
} ?: NO_EDITS

private fun editOf(edit: JsonElement?): TextEdit? {
    val fields = edit as? JsonObject
    val before = fields?.get(BEFORE).string()
    val after = fields?.get(AFTER).string()
    return if (before == null || after == null) null else TextEdit(before, after)
}

/** An edit may have a field the change does not show ("replace all"); then the raw list stays beside the change. */
private fun multiEditOf(list: JsonElement?): AskedEdits? {
    val items = list as? JsonArray ?: return null
    val edits = items.mapNotNull(::editOf)
    val isWhole = edits.size == items.size && items.all { (it as JsonObject).size == 2 }
    return AskedEdits(edits, if (isWhole) setOf(EDITS) else emptySet())
}

private fun wholeText(text: JsonElement?, start: Int?): TextEdit? = text.string()?.let { TextEdit("", it, start) }

/**
 * What the record [line] of a tool result says it changed in the file. A hunk that is no list of texts is left out as
 * a whole: a part of it would read as the whole change.
 */
internal fun patchOf(line: JsonObject): List<DiffHunk> =
    ((line["toolUseResult"] as? JsonObject)?.get("structuredPatch") as? JsonArray).orEmpty().mapNotNull(::hunkOf)

private fun hunkOf(hunk: JsonElement): DiffHunk? {
    val fields = hunk as? JsonObject
    val items = fields?.get("lines") as? JsonArray
    val lines = items?.mapNotNull { it.string() }
    val isWhole = lines != null && lines.isNotEmpty() && lines.size == items.size
    return if (isWhole) DiffHunk(fields["oldStart"].lineNumber(), fields["newStart"].lineNumber(), lines) else null
}

private fun JsonElement?.lineNumber(): Int? =
    (this as? JsonPrimitive)?.takeUnless { it.isString }?.content?.toIntOrNull()?.takeIf { it >= 0 }
