package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.approval.InstallError

/** One entry of ours: [json] at the end of the list [list] (`hooks.Stop`, `permissions.deny`). */
internal data class SettingsEntry(val list: List<String>, val json: String) {
    /** The entry as the consent shows it. */
    val line: String get() = "${list.joinToString(".")}: $json"
}

/** The settings [text] with our entries. [created] names the lists and objects that were not there before. */
internal data class MergedSettings(val text: String, val created: List<String>)

/**
 * Adds our entries to the settings file of the computer's program and removes them again, as text (DEC-121): nothing is
 * written anew, so every byte that is not ours stays as it is. The text may hold secrets of the person, so it lives in
 * memory only and no error carries a part of it. Each edit reads the text once: O(e * n) for e entries, about ten.
 */
internal object SettingsText {
    private const val EMPTY = "{}"

    /** [text] with [entries], or why it cannot be done. A null [text] is a file that does not exist. */
    fun merged(text: String?, entries: List<SettingsEntry>): Outcome<MergedSettings, InstallError> {
        val before = text?.takeIf { it.isNotBlank() } ?: EMPTY
        val root = JsonNode.of(before)
        return when {
            root == null -> Outcome.Failure(InstallError.SettingsUnreadable)
            root.child("disableAllHooks")?.value(before) == "true" -> Outcome.Failure(InstallError.HooksDisabled)
            else -> withEntries(before, entries)
        }
    }

    private fun withEntries(before: String, entries: List<SettingsEntry>): Outcome<MergedSettings, InstallError> {
        var text = before
        val created = mutableListOf<String>()
        for (entry in entries) {
            val (objectName, listName) = entry.list
            text = withMember(text, emptyList(), objectName, "{}", created)
                ?.let { withMember(it, listOf(objectName), listName, "[]", created) }
                ?.let { added(it, entry.list, entry.json) }
                ?: return Outcome.Failure(InstallError.SettingsUnreadable)
        }
        return Outcome.Success(MergedSettings(text, created))
    }

    /** [text] with a member [name] in the object at [path]; one that is there must have the kind of [empty]. */
    private fun withMember(
        text: String,
        path: List<String>,
        name: String,
        empty: String,
        created: MutableList<String>,
    ): String? {
        val parent = find(text, path)?.takeIf { it.isObject } ?: return null
        val present = parent.child(name)
        return if (present == null) {
            created += (path + name).joinToString(".")
            appended(text, parent, "\"$name\":$empty")
        } else {
            text.takeIf { if (empty == EMPTY) present.isObject else present.isArray }
        }
    }

    private fun added(text: String, path: List<String>, json: String): String? =
        find(text, path)?.let { appended(text, it, json) }

    private fun find(text: String, path: List<String>): JsonNode? =
        path.fold(JsonNode.of(text)) { node, name -> node?.child(name) }

    /**
     * [text] without every value of a list that [isOurs] names, and without the [created] lists and objects that are
     * empty then. Null when the text cannot be read; then nothing may be changed.
     */
    fun removed(text: String, created: List<String>, isOurs: (list: List<String>, json: String) -> Boolean): String? {
        var current = text
        while (true) {
            val root = JsonNode.of(current) ?: return null
            current = withoutOne(current, root, isOurs) ?: break
        }
        // The innermost first, so an object of ours is empty when its turn comes.
        return created.sortedByDescending { it.count('.'::equals) }.fold(current) { left, name ->
            withoutEmpty(left, name.split('.'))
        }
    }

    /** Every value of a list that [isOurs] names, as written. */
    fun ours(text: String, isOurs: (list: List<String>, json: String) -> Boolean): List<SettingsEntry>? {
        val root = JsonNode.of(text) ?: return null
        return lists(root).flatMap { (path, list) ->
            list.children.map { SettingsEntry(path, it.value(text)) }.filter { isOurs(path, it.json) }
        }
    }

    private fun lists(root: JsonNode): List<Pair<List<String>, JsonNode>> = root.children
        .filter { it.isObject }
        .flatMap { parent ->
            parent.children.filter { it.isArray }.map { listOf(parent.name.orEmpty(), it.name.orEmpty()) to it }
        }

    private fun withoutOne(text: String, root: JsonNode, isOurs: (List<String>, String) -> Boolean): String? =
        lists(root).firstNotNullOfOrNull { (path, list) ->
            val index = list.children.indexOfFirst { isOurs(path, it.value(text)) }
            if (index < 0) null else without(text, list, index)
        }

    private fun withoutEmpty(text: String, path: List<String>): String {
        val parent = find(text, path.dropLast(1))
        val index = parent?.children?.indexOfFirst { it.name == path.last() } ?: -1
        val isEmpty = index >= 0 && parent?.children?.get(index)?.children?.isEmpty() == true
        return if (parent != null && isEmpty) without(text, parent, index) else text
    }
}
