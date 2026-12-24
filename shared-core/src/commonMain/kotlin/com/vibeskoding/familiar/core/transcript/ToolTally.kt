package com.vibeskoding.familiar.core.transcript

/** What kind of work a tool does, in the order a summary names it. */
public enum class ToolKind { Read, Search, Fetch, Run, Agent, Other, Create, Edit }

/** [count] calls of one [kind]; reads and edits count files, however often each was touched. */
public data class ToolTally(val kind: ToolKind, val count: Int)

/** Names of tools that are not in the list, an MCP server's included, are [ToolKind.Other]. */
private val KINDS: Map<String, ToolKind> = mapOf(
    "Read" to ToolKind.Read,
    "NotebookRead" to ToolKind.Read,
    "Grep" to ToolKind.Search,
    "Glob" to ToolKind.Search,
    "WebSearch" to ToolKind.Search,
    "WebFetch" to ToolKind.Fetch,
    "Bash" to ToolKind.Run,
    "PowerShell" to ToolKind.Run,
    "Task" to ToolKind.Agent,
    "Agent" to ToolKind.Agent,
    "Write" to ToolKind.Create,
    "Edit" to ToolKind.Edit,
    "MultiEdit" to ToolKind.Edit,
    "NotebookEdit" to ToolKind.Edit,
)

private val COUNTS_FILES = setOf(ToolKind.Read, ToolKind.Edit)
private val FILE_FIELDS = setOf("file_path", "notebook_path")

/** The kind of the tool [name]. */
public fun toolKindOf(name: String): ToolKind = KINDS[name] ?: ToolKind.Other

/** What [steps] did, by kind. A call without a file counts as a file of its own. O(steps). */
public fun toolTally(steps: List<ToolStep>): List<ToolTally> = steps.groupBy { toolKindOf(it.name) }
    .map { (kind, calls) -> ToolTally(kind, if (kind in COUNTS_FILES) filesOf(calls) else calls.size) }
    .sortedBy { it.kind }

private fun filesOf(calls: List<ToolStep>): Int {
    val paths = calls.map { call -> call.input.find { it.name in FILE_FIELDS }?.value }
    return paths.filterNotNull().distinct().size + paths.count { it == null }
}
